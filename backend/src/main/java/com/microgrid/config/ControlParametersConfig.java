package com.microgrid.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 控制系统参数配置
 * 将硬编码的控制参数改为可配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "microgrid.control")
public class ControlParametersConfig {

    /**
     * 稳定性控制参数
     */
    private StabilityParams stability = new StabilityParams();

    /**
     * 经济优化参数
     */
    private EconomicParams economic = new EconomicParams();

    /**
     * 功率平衡参数
     */
    private PowerBalanceParams powerBalance = new PowerBalanceParams();

    /**
     * 冲击负载检测参数
     */
    private ImpactLoadParams impactLoad = new ImpactLoadParams();

    /**
     * MPC控制参数
     */
    private MpcParams mpc = new MpcParams();

    @Data
    public static class StabilityParams {
        /** 额定电压 (V) */
        private double voltageNominal = 380.0;
        /** 电压容差 (±%) */
        private double voltageTolerance = 0.05;
        /** 额定频率 (Hz) */
        private double frequencyNominal = 50.0;
        /** 频率容差 (±%) */
        private double frequencyTolerance = 0.004;
        /** 频率下垂系数 (kW/Hz) */
        private double frequencyDroopCoeff = 500.0;
        /** 电压下垂系数 (kVar/%) */
        private double voltageDroopCoeff = 200.0;
        /** 二次调频积分系数 */
        private double secondaryFreqKi = 50.0;
        /** 二次调频积分限幅 (kW) */
        private double secondaryFreqLimit = 200.0;
        /** 最大无功补偿 (kVar) */
        private double maxReactiveCompensation = 500.0;
        /** 相角告警阈值 (°) */
        private double phaseAngleWarningThreshold = 20.0;
        /** 相角错误阈值 (°) */
        private double phaseAngleErrorThreshold = 30.0;
        /** 紧急功率调节量 (kW) */
        private double emergencyPowerAdjustment = 200.0;
    }

    @Data
    public static class EconomicParams {
        /** 峰谷套利SOC上限 (%) */
        private double arbitrageSocMax = 80.0;
        /** 峰谷套利SOC下限 (%) */
        private double arbitrageSocMin = 30.0;
        /** 自发自用SOC上限 (%) */
        private double selfConsumptionSocMax = 90.0;
        /** 自发自用SOC下限 (%) */
        private double selfConsumptionSocMin = 20.0;
        /** 最大充电功率 (kW) */
        private double maxChargePower = 300.0;
        /** 最小动作功率阈值 (kW) */
        private double minActionPower = 50.0;
        /** 功率吸收比例 */
        private double absorbRatio = 0.8;
        /** 功率供应比例 */
        private double supplyRatio = 0.6;
    }

    @Data
    public static class PowerBalanceParams {
        /** 功率平衡死区 (kW) */
        private double deadband = 10.0;
        /** 充电动作阈值 (kW) */
        private double chargeThreshold = 50.0;
        /** 放电动作阈值 (kW) */
        private double dischargeThreshold = -50.0;
        /** 负载切除阈值 (kW) */
        private double loadSheddingThreshold = -200.0;
    }

    @Data
    public static class ImpactLoadParams {
        /** 冲击检测阈值 (kW/s) */
        private double detectionThreshold = 200.0;
        /** 最大响应功率 (kW) */
        private double maxResponsePower = 500.0;
        /** 响应比例 */
        private double responseRatio = 0.8;
        /** 连续冲击告警次数 */
        private int consecutiveAlarmCount = 3;
    }

    @Data
    public static class MpcParams {
        /** 预测时域 (步) */
        private int horizon = 24;
        /** 经济性权重 */
        private double costWeight = 0.35;
        /** 稳定性权重 */
        private double stabilityWeight = 0.35;
        /** 电池寿命权重 */
        private double batteryLifeWeight = 0.15;
        /** 自发自用权重 */
        private double selfConsumptionWeight = 0.15;
        /** 不确定性裕度 */
        private double uncertaintyMargin = 0.1;
        /** SOC下限 (%) */
        private double socMin = 10.0;
        /** SOC上限 (%) */
        private double socMax = 90.0;
    }
}
