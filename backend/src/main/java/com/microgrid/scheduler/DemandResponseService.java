package com.microgrid.scheduler;

import com.microgrid.entity.Load;
import com.microgrid.service.AlarmService;
import com.microgrid.service.GridExportService;
import com.microgrid.service.LoadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 需求响应服务
 * 负责基于电价和功率平衡的负载智能调度
 * 从ControlLoopScheduler拆分出来，降低职责复杂度
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DemandResponseService {

    private final LoadService loadService;
    private final AlarmService alarmService;
    private final GridExportService gridExportService;
    private final PowerBalanceController powerBalanceController;

    // 需求响应参数
    private static final double GRID_IMPORT_THRESHOLD = 100.0; // 触发需求响应的购电阈值 (kW)
    private static final double MAX_REDUCTION_RATIO = 0.5;     // 最大削减比例
    private static final double MAX_REDUCTION_POWER = 200.0;   // 最大削减功率 (kW)
    private static final int DR_PRIORITY_THRESHOLD = 3;        // 参与需求响应的最高优先级

    /**
     * 执行需求响应
     */
    public void executeDemandResponse(double powerImbalance) {
        int currentHour = LocalTime.now().getHour();
        String period = gridExportService.getPricePeriod(currentHour);
        double currentPrice = gridExportService.getImportPrice(period);

        switch (period) {
            case "PEAK":
                executePeakDemandResponse(powerImbalance, currentPrice);
                break;
            case "VALLEY":
                executeValleyLoadRestore(currentPrice);
                break;
            default:
                executeNormalBalancing(powerImbalance);
                break;
        }
    }

    /**
     * 峰时需求响应：切除低优先级负载
     */
    private void executePeakDemandResponse(double powerImbalance, double currentPrice) {
        // 计算需要从电网购买的功率
        double gridImport = Math.max(0, -powerImbalance);

        // 如果购电功率超过阈值，启动需求响应
        if (gridImport > GRID_IMPORT_THRESHOLD) {
            List<Load> loads = loadService.listLoads();

            // 获取可参与需求响应的负载
            List<Load> drLoads = loads.stream()
                .filter(l -> l.getIsSheddable() == 1
                        && "ON".equals(l.getStatus())
                        && l.getPriority() <= DR_PRIORITY_THRESHOLD
                        && !"PRODUCTION".equals(l.getType()))
                .sorted(Comparator.comparingInt(Load::getPriority))
                .collect(Collectors.toList());

            double targetReduction = Math.min(gridImport * MAX_REDUCTION_RATIO, MAX_REDUCTION_POWER);
            double reducedPower = 0;

            for (Load load : drLoads) {
                if (reducedPower >= targetReduction) break;

                try {
                    loadService.switchLoad(load.getId(), "OFF");
                    reducedPower += load.getRatedPower().doubleValue();

                    powerBalanceController.recordDispatch("DEMAND_RESPONSE_SHED", "LOAD", load.getId(),
                        load.getRatedPower(), BigDecimal.ZERO,
                        String.format("需求响应切除(电价:%.2f元/kWh,优先级:%d)", currentPrice, load.getPriority()));

                    log.info("需求响应: 峰时电价{}元/kWh，切除负载{} (优先级:{}, 功率:{}kW)",
                        currentPrice, load.getName(), load.getPriority(), load.getRatedPower());

                    alarmService.createAlarm("INFO", "LOAD", load.getId(),
                        String.format("负载%s参与需求响应已切除(峰时电价%.2f元/kWh)", load.getName(), currentPrice));
                } catch (Exception e) {
                    log.warn("需求响应切除负载{}失败: {}", load.getName(), e.getMessage());
                }
            }

            if (reducedPower > 0) {
                double savedCost = reducedPower * currentPrice / 60; // 每分钟节省成本
                log.info("需求响应: 本次减少购电{}kW，预计节省成本{:.2f}元/分钟", reducedPower, savedCost);
            }
        }
    }

    /**
     * 谷时负载恢复：恢复被需求响应切除的负载
     */
    private void executeValleyLoadRestore(double currentPrice) {
        List<Load> loads = loadService.listLoads();

        // 获取被切除的可调负载
        List<Load> shedLoads = loads.stream()
            .filter(l -> l.getIsSheddable() == 1
                    && "OFF".equals(l.getStatus())
                    && l.getPriority() <= DR_PRIORITY_THRESHOLD)
            .sorted(Comparator.comparingInt(Load::getPriority).reversed())
            .collect(Collectors.toList());

        // 谷时恢复负载，利用低价电
        for (Load load : shedLoads) {
            try {
                loadService.switchLoad(load.getId(), "ON");

                powerBalanceController.recordDispatch("DEMAND_RESPONSE_RESTORE", "LOAD", load.getId(),
                    BigDecimal.ZERO, load.getRatedPower(),
                    String.format("需求响应恢复(电价:%.2f元/kWh,优先级:%d)", currentPrice, load.getPriority()));

                log.info("需求响应: 谷时电价{}元/kWh，恢复负载{} (优先级:{}, 功率:{}kW)",
                    currentPrice, load.getName(), load.getPriority(), load.getRatedPower());
            } catch (Exception e) {
                log.warn("需求响应恢复负载{}失败: {}", load.getName(), e.getMessage());
            }
        }
    }

    /**
     * 平时功率平衡调节
     */
    private void executeNormalBalancing(double powerImbalance) {
        List<Load> loads = loadService.listLoads();

        // 功率严重不足时，切除部分低优先级负载
        if (powerImbalance < -200) {
            List<Load> lowPriorityLoads = loads.stream()
                .filter(l -> l.getIsSheddable() == 1
                        && "ON".equals(l.getStatus())
                        && l.getPriority() <= 2)
                .sorted(Comparator.comparingInt(Load::getPriority))
                .limit(1)
                .collect(Collectors.toList());

            for (Load load : lowPriorityLoads) {
                try {
                    loadService.switchLoad(load.getId(), "OFF");
                    powerBalanceController.recordDispatch("BALANCE_SHED", "LOAD", load.getId(),
                        load.getRatedPower(), BigDecimal.ZERO,
                        "功率平衡切除(平时电价)");
                    log.info("功率平衡: 切除低优先级负载{}", load.getName());
                } catch (Exception e) {
                    log.warn("切除负载失败: {}", e.getMessage());
                }
            }
        }

        // 功率充足时，恢复被切除的负载
        if (powerImbalance > 100) {
            List<Load> shedLoads = loads.stream()
                .filter(l -> l.getIsSheddable() == 1 && "OFF".equals(l.getStatus()))
                .sorted(Comparator.comparingInt(Load::getPriority).reversed())
                .limit(1)
                .collect(Collectors.toList());

            for (Load load : shedLoads) {
                try {
                    loadService.switchLoad(load.getId(), "ON");
                    powerBalanceController.recordDispatch("BALANCE_RESTORE", "LOAD", load.getId(),
                        BigDecimal.ZERO, load.getRatedPower(),
                        "功率平衡恢复(平时电价)");
                    log.info("功率平衡: 恢复负载{}", load.getName());
                } catch (Exception e) {
                    log.warn("恢复负载失败: {}", e.getMessage());
                }
            }
        }
    }

    /**
     * 获取需求响应状态
     */
    public DemandResponseStatus getDemandResponseStatus() {
        List<Load> loads = loadService.listLoads();
        
        long totalLoads = loads.size();
        long drEligibleLoads = loads.stream()
            .filter(l -> l.getIsSheddable() == 1 && l.getPriority() <= DR_PRIORITY_THRESHOLD)
            .count();
        long currentlyShed = loads.stream()
            .filter(l -> l.getIsSheddable() == 1 && "OFF".equals(l.getStatus()))
            .count();
        
        double shedPower = loads.stream()
            .filter(l -> l.getIsSheddable() == 1 && "OFF".equals(l.getStatus()))
            .mapToDouble(l -> l.getRatedPower().doubleValue())
            .sum();

        return new DemandResponseStatus(totalLoads, drEligibleLoads, currentlyShed, shedPower);
    }

    /**
     * 需求响应状态数据类
     */
    public static class DemandResponseStatus {
        public final long totalLoads;
        public final long drEligibleLoads;
        public final long currentlyShedLoads;
        public final double shedPower;

        public DemandResponseStatus(long totalLoads, long drEligibleLoads, 
                                   long currentlyShedLoads, double shedPower) {
            this.totalLoads = totalLoads;
            this.drEligibleLoads = drEligibleLoads;
            this.currentlyShedLoads = currentlyShedLoads;
            this.shedPower = shedPower;
        }
    }
}
