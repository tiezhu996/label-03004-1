package com.microgrid.scheduler;

import com.microgrid.config.ControlParametersConfig;
import com.microgrid.service.AlarmService;
import com.microgrid.service.GridService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 电压/频率稳定性控制器
 * 负责电压、频率、相角的稳定性控制
 * 实现下垂控制、二次调频、无功补偿等功能
 * 从ControlLoopScheduler拆分出来，降低职责复杂度
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StabilityController {

    private final GridService gridService;
    private final AlarmService alarmService;
    private final PowerBalanceController powerBalanceController;
    private final ControlParametersConfig config;

    // 运行时状态
    private double frequencyIntegral = 0;
    private double reactiveCompensation = 0;

    /**
     * 执行稳定性控制
     */
    public void stabilizeSystem(Map<String, Object> gridStatus, double powerImbalance) {
        String mode = (String) gridStatus.get("mode");
        ControlParametersConfig.StabilityParams params = config.getStability();

        // 仅在孤岛模式下需要主动稳定控制
        if (!"ISLANDED".equals(mode)) {
            resetIntegrators();
            return;
        }

        BigDecimal voltage = (BigDecimal) gridStatus.get("voltage");
        BigDecimal frequency = (BigDecimal) gridStatus.get("frequency");
        BigDecimal phaseAngle = (BigDecimal) gridStatus.get("phaseAngle");

        double voltageDeviation = (voltage.doubleValue() - params.getVoltageNominal()) / params.getVoltageNominal();
        double frequencyDeviation = (frequency.doubleValue() - params.getFrequencyNominal()) / params.getFrequencyNominal();
        double phaseAngleValue = phaseAngle != null ? phaseAngle.doubleValue() : 0;

        // 1. 一次调频（下垂控制）
        double primaryFreqPower = executePrimaryFrequencyControl(frequencyDeviation);

        // 2. 二次调频（消除稳态频率偏差）
        double secondaryFreqPower = executeSecondaryFrequencyControl(frequencyDeviation);

        // 3. 电压-无功控制
        double reactiveAdjustment = executeVoltageControl(voltageDeviation);

        // 4. 相角稳定控制
        executePhaseAngleControl(phaseAngleValue, gridStatus);

        // 5. 综合功率调节
        double totalPowerAdjustment = primaryFreqPower + secondaryFreqPower;
        executeStabilityPowerAdjustment(voltageDeviation, frequencyDeviation, totalPowerAdjustment);

        log.debug("稳定性控制: 频率偏差={}Hz, 电压偏差={}%, 相角={}°, 一次调频={}kW, 二次调频={}kW, 无功补偿={}kVar",
            frequencyDeviation * params.getFrequencyNominal(), voltageDeviation * 100, phaseAngleValue,
            primaryFreqPower, secondaryFreqPower, reactiveAdjustment);
    }

    /**
     * 一次调频 - 下垂控制
     * P = P0 - Kf * Δf
     */
    private double executePrimaryFrequencyControl(double frequencyDeviation) {
        ControlParametersConfig.StabilityParams params = config.getStability();
        double frequencyDeviationHz = frequencyDeviation * params.getFrequencyNominal();
        return gridService.droopControl(frequencyDeviationHz, params.getFrequencyDroopCoeff());
    }

    /**
     * 二次调频 - 积分控制消除稳态偏差
     * ΔP = Ki * ∫Δf dt
     */
    private double executeSecondaryFrequencyControl(double frequencyDeviation) {
        ControlParametersConfig.StabilityParams params = config.getStability();
        double frequencyDeviationHz = frequencyDeviation * params.getFrequencyNominal();
        
        // 积分频率偏差
        frequencyIntegral += frequencyDeviationHz * 0.005; // 5秒采样周期
        
        // 积分限幅
        double integralLimit = params.getSecondaryFreqLimit() / params.getSecondaryFreqKi();
        frequencyIntegral = Math.max(-integralLimit, Math.min(integralLimit, frequencyIntegral));
        
        return -params.getSecondaryFreqKi() * frequencyIntegral;
    }

    /**
     * 电压-无功控制
     * Q = Q0 - Kv * ΔV%
     */
    private double executeVoltageControl(double voltageDeviation) {
        ControlParametersConfig.StabilityParams params = config.getStability();
        double reactiveAdjustment = gridService.voltageQDroopControl(voltageDeviation, params.getVoltageDroopCoeff());
        
        // 更新无功补偿状态
        reactiveCompensation += reactiveAdjustment * 0.1; // 渐进调节
        double maxReactive = params.getMaxReactiveCompensation();
        reactiveCompensation = Math.max(-maxReactive, Math.min(maxReactive, reactiveCompensation));
        
        // 记录无功补偿动作（实际系统中会控制SVG/SVC等设备）
        if (Math.abs(reactiveAdjustment) > 50) {
            log.info("无功补偿调节: {}kVar -> {}kVar", 
                reactiveCompensation - reactiveAdjustment * 0.1, reactiveCompensation);
        }
        
        return reactiveCompensation;
    }

    /**
     * 相角稳定控制
     */
    private void executePhaseAngleControl(double phaseAngleValue, Map<String, Object> gridStatus) {
        ControlParametersConfig.StabilityParams params = config.getStability();
        Boolean phaseAngleStable = (Boolean) gridStatus.get("phaseAngleStable");
        
        if (phaseAngleStable != null && !phaseAngleStable) {
            log.warn("相角不稳定: {}°，执行紧急功率调节", phaseAngleValue);
            
            // 相角过大时需要紧急调节
            if (Math.abs(phaseAngleValue) > params.getPhaseAngleWarningThreshold()) {
                double emergencyPower = params.getEmergencyPowerAdjustment();
                if (phaseAngleValue > 0) {
                    powerBalanceController.executeBatteryDischarge(emergencyPower);
                } else {
                    powerBalanceController.executeBatteryCharge(emergencyPower);
                }
                alarmService.createAlarm("WARNING", "SYSTEM", null,
                    String.format("相角偏差过大(%.1f°)，已执行紧急功率调节", phaseAngleValue));
            }
        }

        // 相角变化率监测
        if (Math.abs(phaseAngleValue) > params.getPhaseAngleErrorThreshold()) {
            alarmService.createAlarm("ERROR", "SYSTEM", null,
                String.format("相角偏差超限(%.1f°)，系统可能失稳", phaseAngleValue));
        }
    }

    /**
     * 执行稳定性功率调节
     */
    private void executeStabilityPowerAdjustment(double voltageDeviation, double frequencyDeviation, 
                                                  double totalPowerAdjustment) {
        ControlParametersConfig.StabilityParams params = config.getStability();
        
        // 电压偏低或频率偏低 -> 需要更多功率 -> 电池放电或切负载
        if (voltageDeviation < -params.getVoltageTolerance() || frequencyDeviation < -params.getFrequencyTolerance()) {
            double requiredPower = Math.abs(totalPowerAdjustment) * 1.2; // 过补偿20%

            // 优先使用电池
            powerBalanceController.executeBatteryDischarge(requiredPower * 0.7);

            // 如果电池不足，切除低优先级负载
            if (requiredPower > 300) {
                powerBalanceController.executeLoadShedding(requiredPower * 0.3);
            }

            log.info("稳定性控制: 电压偏差{}%, 频率偏差{}Hz，执行功率补偿{}kW",
                voltageDeviation * 100, frequencyDeviation * params.getFrequencyNominal(), requiredPower);
        }

        // 电压偏高或频率偏高 -> 功率过剩 -> 电池充电或恢复负载
        if (voltageDeviation > params.getVoltageTolerance() || frequencyDeviation > params.getFrequencyTolerance()) {
            double excessPower = Math.abs(totalPowerAdjustment) * 1.2;

            powerBalanceController.executeBatteryCharge(excessPower * 0.7);
            powerBalanceController.executeLoadRestore();

            log.info("稳定性控制: 电压偏差{}%, 频率偏差{}Hz，执行功率消纳{}kW",
                voltageDeviation * 100, frequencyDeviation * params.getFrequencyNominal(), excessPower);
        }
    }

    /**
     * 重置积分器
     */
    private void resetIntegrators() {
        frequencyIntegral = 0;
        reactiveCompensation = 0;
    }

    /**
     * 获取当前无功补偿量
     */
    public double getReactiveCompensation() {
        return reactiveCompensation;
    }

    /**
     * 获取二次调频积分值
     */
    public double getFrequencyIntegral() {
        return frequencyIntegral;
    }
}
