package com.microgrid.scheduler;

import com.microgrid.service.BatteryService;
import com.microgrid.service.GridExportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/**
 * 经济优化控制器
 * 负责基于电价的经济优化调度
 * 包括峰谷套利、储能调度优化等
 * 从ControlLoopScheduler拆分出来，降低职责复杂度
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EconomicOptimizer {

    private final BatteryService batteryService;
    private final GridExportService gridExportService;
    private final PowerBalanceController powerBalanceController;

    /**
     * 执行经济优化控制
     */
    public void executeEconomicOptimization(double powerImbalance, double pvPower, double windPower) {
        int currentHour = LocalTime.now().getHour();
        String period = gridExportService.getPricePeriod(currentHour);
        double currentPrice = gridExportService.getImportPrice(period);

        // 获取电池状态
        List<Map<String, Object>> batteryData = batteryService.getRealtimeData();
        double avgSoc = batteryData.stream()
            .mapToDouble(b -> ((BigDecimal) b.get("soc")).doubleValue())
            .average()
            .orElse(50);

        // 1. 峰谷套利策略
        executePeakValleyArbitrage(period, avgSoc, powerImbalance, currentPrice);

        // 2. 处理电网交换（记录交易）
        gridExportService.processGridExchange(powerImbalance, pvPower, windPower);

        // 3. 自发自用优化
        optimizeSelfConsumption(powerImbalance, avgSoc, period);
    }

    /**
     * 峰谷套利策略
     * 谷时充电，峰时放电
     */
    private void executePeakValleyArbitrage(String period, double avgSoc, 
                                            double powerImbalance, double currentPrice) {
        switch (period) {
            case "VALLEY":
                // 谷时电价：优先充电
                if (avgSoc < 80) {
                    double chargePower = Math.min(300, (80 - avgSoc) * 20);
                    if (chargePower > 50) {
                        powerBalanceController.executeBatteryCharge(chargePower);
                        log.info("经济优化: 谷时电价{}元/kWh，执行充电{}kW (SOC:{}%)", 
                            currentPrice, chargePower, avgSoc);
                    }
                }
                break;

            case "PEAK":
                // 峰时电价：优先放电（如果有功率缺口）
                if (powerImbalance < -50 && avgSoc > 30) {
                    double dischargePower = Math.min(Math.abs(powerImbalance), (avgSoc - 30) * 20);
                    if (dischargePower > 50) {
                        powerBalanceController.executeBatteryDischarge(dischargePower);
                        log.info("经济优化: 峰时电价{}元/kWh，执行放电{}kW (SOC:{}%)", 
                            currentPrice, dischargePower, avgSoc);
                    }
                }
                break;

            default:
                // 平时：根据功率平衡适度调整
                break;
        }
    }

    /**
     * 自发自用优化
     * 最大化本地消纳可再生能源
     */
    private void optimizeSelfConsumption(double powerImbalance, double avgSoc, String period) {
        // 功率过剩时，优先储能吸收
        if (powerImbalance > 100 && avgSoc < 90) {
            double absorbPower = Math.min(powerImbalance * 0.8, (90 - avgSoc) * 15);
            if (absorbPower > 30) {
                powerBalanceController.executeBatteryCharge(absorbPower);
                log.debug("自发自用优化: 储能吸收过剩功率{}kW", absorbPower);
            }
        }

        // 功率不足时，优先使用储能（非谷时）
        if (powerImbalance < -50 && avgSoc > 20 && !"VALLEY".equals(period)) {
            double supplyPower = Math.min(Math.abs(powerImbalance) * 0.6, (avgSoc - 20) * 15);
            if (supplyPower > 30) {
                powerBalanceController.executeBatteryDischarge(supplyPower);
                log.debug("自发自用优化: 储能供电{}kW", supplyPower);
            }
        }
    }

    /**
     * 计算预期节省成本
     */
    public double calculateExpectedSavings(double peakDischarge, double valleyCharge) {
        double peakPrice = gridExportService.getImportPrice("PEAK");
        double valleyPrice = gridExportService.getImportPrice("VALLEY");
        
        // 峰时放电节省的购电成本
        double peakSavings = peakDischarge * peakPrice;
        
        // 谷时充电的成本
        double valleyCost = valleyCharge * valleyPrice;
        
        return peakSavings - valleyCost;
    }

    /**
     * 获取优化建议
     */
    public Map<String, Object> getOptimizationSuggestions() {
        int currentHour = LocalTime.now().getHour();
        String period = gridExportService.getPricePeriod(currentHour);
        
        List<Map<String, Object>> batteryData = batteryService.getRealtimeData();
        double avgSoc = batteryData.stream()
            .mapToDouble(b -> ((BigDecimal) b.get("soc")).doubleValue())
            .average()
            .orElse(50);

        String suggestion;
        String action;
        double recommendedPower = 0;

        switch (period) {
            case "VALLEY":
                if (avgSoc < 80) {
                    suggestion = "当前为谷时电价，建议充电至80%SOC";
                    action = "CHARGE";
                    recommendedPower = Math.min(300, (80 - avgSoc) * 20);
                } else {
                    suggestion = "当前为谷时电价，SOC已充足";
                    action = "STANDBY";
                }
                break;
            case "PEAK":
                if (avgSoc > 30) {
                    suggestion = "当前为峰时电价，建议放电供应负载";
                    action = "DISCHARGE";
                    recommendedPower = Math.min(300, (avgSoc - 30) * 20);
                } else {
                    suggestion = "当前为峰时电价，SOC偏低，建议保持待机";
                    action = "STANDBY";
                }
                break;
            default:
                suggestion = "当前为平时电价，根据功率平衡自动调节";
                action = "AUTO";
        }

        return Map.of(
            "period", period,
            "currentSoc", avgSoc,
            "suggestion", suggestion,
            "recommendedAction", action,
            "recommendedPower", recommendedPower
        );
    }
}
