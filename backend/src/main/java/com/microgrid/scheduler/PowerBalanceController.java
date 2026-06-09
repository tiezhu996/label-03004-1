package com.microgrid.scheduler;

import com.microgrid.entity.BatterySystem;
import com.microgrid.entity.DispatchRecord;
import com.microgrid.entity.Load;
import com.microgrid.mapper.DispatchRecordMapper;
import com.microgrid.service.AlarmService;
import com.microgrid.service.BatteryService;
import com.microgrid.service.LoadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 功率平衡控制器
 * 负责执行储能充放电和负载切除/恢复操作
 * 从ControlLoopScheduler拆分出来，降低职责复杂度
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PowerBalanceController {

    private final BatteryService batteryService;
    private final LoadService loadService;
    private final AlarmService alarmService;
    private final DispatchRecordMapper dispatchRecordMapper;

    /**
     * 执行控制动作
     */
    public void executeControlAction(String action, double controlOutput, double powerImbalance) {
        if (action == null || "NONE".equals(action) || "MAINTAIN".equals(action)) {
            return;
        }

        switch (action) {
            case "CHARGE_BATTERY":
                executeBatteryCharge(Math.abs(controlOutput));
                break;
            case "DISCHARGE_BATTERY":
                executeBatteryDischarge(Math.abs(controlOutput));
                break;
            case "REDUCE_LOAD":
                executeLoadShedding(Math.abs(powerImbalance));
                break;
            case "INCREASE_LOAD":
                executeLoadRestore();
                break;
            default:
                log.debug("未知控制动作: {}", action);
        }
    }

    /**
     * 执行电池充电
     */
    public void executeBatteryCharge(double targetPower) {
        if (targetPower <= 0) return;
        
        List<BatterySystem> batteries = batteryService.listSystems();
        double remainingPower = targetPower;

        for (BatterySystem battery : batteries) {
            if (remainingPower <= 0) break;

            try {
                double maxCharge = battery.getMaxChargeRate().doubleValue();
                double chargePower = Math.min(remainingPower, maxCharge);

                batteryService.charge(battery.getId(), BigDecimal.valueOf(chargePower));
                remainingPower -= chargePower;

                recordDispatch("CHARGE", "BATTERY", battery.getId(),
                    BigDecimal.ZERO, BigDecimal.valueOf(chargePower), "自动控制充电");

                log.info("自动控制: 电池{}充电 {}kW", battery.getName(), chargePower);
            } catch (Exception e) {
                log.warn("电池{}充电失败: {}", battery.getName(), e.getMessage());
            }
        }
    }

    /**
     * 执行电池放电
     */
    public void executeBatteryDischarge(double targetPower) {
        if (targetPower <= 0) return;
        
        List<BatterySystem> batteries = batteryService.listSystems();
        double remainingPower = targetPower;

        for (BatterySystem battery : batteries) {
            if (remainingPower <= 0) break;

            try {
                double maxDischarge = battery.getMaxDischargeRate().doubleValue();
                double dischargePower = Math.min(remainingPower, maxDischarge);

                batteryService.discharge(battery.getId(), BigDecimal.valueOf(dischargePower));
                remainingPower -= dischargePower;

                recordDispatch("DISCHARGE", "BATTERY", battery.getId(),
                    BigDecimal.ZERO, BigDecimal.valueOf(-dischargePower), "自动控制放电");

                log.info("自动控制: 电池{}放电 {}kW", battery.getName(), dischargePower);
            } catch (Exception e) {
                log.warn("电池{}放电失败: {}", battery.getName(), e.getMessage());
            }
        }
    }

    /**
     * 执行负载切除 - 按优先级从低到高切除
     */
    public void executeLoadShedding(double targetReduction) {
        if (targetReduction <= 0) return;
        
        List<Load> loads = loadService.listLoads();

        List<Load> sheddableLoads = loads.stream()
            .filter(l -> l.getIsSheddable() == 1 && "ON".equals(l.getStatus()))
            .sorted(Comparator.comparingInt(Load::getPriority))
            .collect(Collectors.toList());

        double reducedPower = 0;

        for (Load load : sheddableLoads) {
            if (reducedPower >= targetReduction) break;

            try {
                loadService.switchLoad(load.getId(), "OFF");
                reducedPower += load.getRatedPower().doubleValue();

                recordDispatch("SHED", "LOAD", load.getId(),
                    load.getRatedPower(), BigDecimal.ZERO,
                    "自动切除负载(优先级:" + load.getPriority() + ")");

                log.info("自动控制: 切除负载{} (优先级:{}, 功率:{}kW)",
                    load.getName(), load.getPriority(), load.getRatedPower());

                alarmService.createAlarm("WARNING", "LOAD", load.getId(),
                    "负载" + load.getName() + "已被自动切除");
            } catch (Exception e) {
                log.warn("切除负载{}失败: {}", load.getName(), e.getMessage());
            }
        }
    }

    /**
     * 执行负载恢复 - 按优先级从高到低恢复
     */
    public void executeLoadRestore() {
        List<Load> loads = loadService.listLoads();

        List<Load> offLoads = loads.stream()
            .filter(l -> l.getIsSheddable() == 1 && "OFF".equals(l.getStatus()))
            .sorted(Comparator.comparingInt(Load::getPriority).reversed())
            .collect(Collectors.toList());

        if (!offLoads.isEmpty()) {
            Load load = offLoads.get(0);
            try {
                loadService.switchLoad(load.getId(), "ON");

                recordDispatch("RESTORE", "LOAD", load.getId(),
                    BigDecimal.ZERO, load.getRatedPower(),
                    "自动恢复负载(优先级:" + load.getPriority() + ")");

                log.info("自动控制: 恢复负载{} (优先级:{}, 功率:{}kW)",
                    load.getName(), load.getPriority(), load.getRatedPower());
            } catch (Exception e) {
                log.warn("恢复负载{}失败: {}", load.getName(), e.getMessage());
            }
        }
    }

    /**
     * 记录调度操作
     */
    public void recordDispatch(String action, String targetType, Long targetId,
            BigDecimal beforeValue, BigDecimal afterValue, String reason) {
        try {
            DispatchRecord record = new DispatchRecord();
            record.setAction(action);
            record.setTargetType(targetType);
            record.setTargetId(targetId);
            record.setBeforeValue(beforeValue);
            record.setAfterValue(afterValue);
            record.setReason(reason);
            record.setCreateTime(LocalDateTime.now());
            dispatchRecordMapper.insert(record);
        } catch (Exception e) {
            log.warn("记录调度失败: {}", e.getMessage());
        }
    }
}
