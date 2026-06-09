package com.microgrid.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

/**
 * 电气仿真服务 - 基于简化潮流计算的电气参数仿真
 * 
 * 采用的物理模型：
 * 1. 节点电压方程：V = V0 - Z * I (考虑线路阻抗)
 * 2. 功率方程：S = V * I* = P + jQ
 * 3. 频率-功率下垂控制：Δf = -Kf * ΔP
 * 4. 电压-无功下垂控制：ΔV = -Kv * ΔQ
 * 5. 相角-功率关系：δ = arcsin(P * X / (V1 * V2))
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ElectricalSimulationService {

    // 系统额定参数 (基于IEEE标准)
    private static final double NOMINAL_VOLTAGE = 380.0;      // 额定线电压 (V)
    private static final double NOMINAL_FREQUENCY = 50.0;     // 额定频率 (Hz)
    private static final double BASE_POWER = 1000.0;          // 基准功率 (kVA)
    private static final double BASE_IMPEDANCE = NOMINAL_VOLTAGE * NOMINAL_VOLTAGE / (BASE_POWER * 1000); // 基准阻抗
    
    // 线路参数 (典型低压配电线路)
    private static final double LINE_R_PER_KM = 0.164;        // 线路电阻 (Ω/km) - 95mm² 铝芯电缆
    private static final double LINE_X_PER_KM = 0.078;        // 线路电抗 (Ω/km)
    private static final double LINE_B_PER_KM = 0.0001;       // 线路电纳 (S/km)
    
    // 变压器参数
    private static final double TRANSFORMER_R = 0.01;         // 变压器电阻 (p.u.)
    private static final double TRANSFORMER_X = 0.06;         // 变压器电抗 (p.u.)
    
    // 下垂控制参数 (基于典型微网设置)
    private static final double FREQ_DROOP_COEFF = 0.04;      // 频率下垂系数 (4%)
    private static final double VOLT_DROOP_COEFF = 0.05;      // 电压下垂系数 (5%)
    private static final double INERTIA_CONSTANT = 5.0;       // 惯性常数 H (s)
    
    // 系统状态
    private double busVoltage = NOMINAL_VOLTAGE;
    private double busFrequency = NOMINAL_FREQUENCY;
    private double busPhaseAngle = 0;
    private double totalActivePower = 0;
    private double totalReactivePower = 0;
    private double lastPowerImbalance = 0;
    private long lastUpdateTime = System.currentTimeMillis();

    /**
     * 更新系统母线状态 - 基于摇摆方程和潮流计算
     * 
     * 摇摆方程: 2H * d²δ/dt² = Pm - Pe - D * dδ/dt
     * 频率动态: df/dt = (Pm - Pe) / (2H * f0)
     * 
     * @param totalGeneration 总发电功率 (kW)
     * @param totalLoad 总负载功率 (kW)
     * @param batteryPower 储能功率 (kW, 正为放电)
     * @param gridConnected 是否并网
     */
    public void updateBusState(double totalGeneration, double totalLoad, 
                               double batteryPower, boolean gridConnected) {
        long currentTime = System.currentTimeMillis();
        double dt = (currentTime - lastUpdateTime) / 1000.0; // 时间步长(秒)
        if (dt <= 0) dt = 0.1;
        
        // 功率平衡计算
        double powerBalance = totalGeneration + batteryPower - totalLoad;
        totalActivePower = powerBalance;
        
        // 估算无功功率 (基于典型功率因数)
        double avgPowerFactor = 0.9;
        totalReactivePower = Math.abs(totalLoad) * Math.tan(Math.acos(avgPowerFactor));
        
        if (gridConnected) {
            // 并网模式：电网作为无穷大母线，维持电压和频率
            // 电压受线路阻抗影响有小幅波动
            double gridImpedanceDrop = Math.abs(powerBalance) * 0.001; // 简化的阻抗压降
            busVoltage = NOMINAL_VOLTAGE - gridImpedanceDrop + gaussianNoise(0.5);
            busVoltage = clamp(busVoltage, 370, 390);
            
            busFrequency = NOMINAL_FREQUENCY + gaussianNoise(0.01);
            busFrequency = clamp(busFrequency, 49.95, 50.05);
            
            busPhaseAngle = 0; // 与电网同步
        } else {
            // 孤岛模式：基于摇摆方程计算频率动态
            double powerImbalancePU = powerBalance / BASE_POWER;
            
            // 频率动态方程: df/dt = (Pm - Pe) / (2H)
            double dfdt = powerImbalancePU / (2 * INERTIA_CONSTANT);
            
            // 下垂控制响应
            double droopResponse = -FREQ_DROOP_COEFF * powerImbalancePU * NOMINAL_FREQUENCY;
            
            // 频率更新 (考虑惯性和下垂控制)
            double frequencyChange = dfdt * dt + droopResponse * 0.1;
            busFrequency = busFrequency + frequencyChange;
            busFrequency = clamp(busFrequency, 49.0, 51.0);
            
            // 相角动态: dδ/dt = 2π * Δf
            double phaseAngleChange = 2 * Math.PI * (busFrequency - NOMINAL_FREQUENCY) * dt;
            busPhaseAngle = busPhaseAngle + Math.toDegrees(phaseAngleChange);
            // 归一化到 [-180, 180]
            while (busPhaseAngle > 180) busPhaseAngle -= 360;
            while (busPhaseAngle < -180) busPhaseAngle += 360;
            
            // 电压动态 (基于无功功率和下垂控制)
            double reactivePowerPU = totalReactivePower / BASE_POWER;
            double voltageDeviation = -VOLT_DROOP_COEFF * reactivePowerPU * NOMINAL_VOLTAGE;
            
            // 功率不平衡也影响电压
            voltageDeviation += -0.02 * powerImbalancePU * NOMINAL_VOLTAGE;
            
            busVoltage = NOMINAL_VOLTAGE + voltageDeviation + gaussianNoise(1.0);
            busVoltage = clamp(busVoltage, 342, 418); // ±10%
        }
        
        lastPowerImbalance = powerBalance;
        lastUpdateTime = currentTime;
    }

    /**
     * 计算设备端电压 - 基于潮流方程
     * 
     * 电压降落公式: ΔV = (P*R + Q*X) / V + j(P*X - Q*R) / V
     * 简化为: |ΔV| ≈ (P*R + Q*X) / V
     */
    public double calculateDeviceVoltage(double distanceFromBus, double devicePower, double powerFactor) {
        // 计算线路阻抗
        double R = LINE_R_PER_KM * distanceFromBus;
        double X = LINE_X_PER_KM * distanceFromBus;
        
        // 计算有功和无功功率
        double P = Math.abs(devicePower);
        double Q = P * Math.tan(Math.acos(powerFactor));
        
        // 电压降落计算 (kW -> W)
        double voltageDrop = (P * 1000 * R + Q * 1000 * X) / (Math.sqrt(3) * busVoltage);
        
        // 发电设备电压略高，负载设备电压略低
        double deviceVoltage;
        if (devicePower > 0) {
            deviceVoltage = busVoltage + voltageDrop * 0.3;
        } else {
            deviceVoltage = busVoltage - voltageDrop;
        }
        
        // 添加测量噪声
        deviceVoltage += gaussianNoise(0.5);
        
        return clamp(deviceVoltage, 342, 418);
    }

    /**
     * 计算设备电流 - 基于功率方程
     * I = S / (√3 * V) = P / (√3 * V * cosφ)
     */
    public double calculateCurrent(double power, double voltage, double powerFactor) {
        if (power <= 0 || voltage <= 0) return 0;
        return power * 1000 / (Math.sqrt(3) * voltage * powerFactor);
    }
    
    /**
     * 高斯噪声生成 - 模拟测量误差
     */
    private double gaussianNoise(double stdDev) {
        return stdDev * Math.sqrt(-2 * Math.log(Math.random())) * Math.cos(2 * Math.PI * Math.random());
    }
    
    /**
     * 数值限幅
     */
    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * 获取光伏系统电气参数
     * @param power 输出功率 (kW)
     * @param systemId 系统ID (用于确定电气位置)
     * @return 电气参数 Map
     */
    public Map<String, BigDecimal> getPvElectricalParams(double power, long systemId) {
        Map<String, BigDecimal> params = new HashMap<>();
        
        // 光伏逆变器功率因数通常为1或可调
        double powerFactor = 0.98;
        double distance = 0.1 + (systemId % 3) * 0.05; // 根据ID模拟不同位置
        
        double voltage = calculateDeviceVoltage(distance, power, powerFactor);
        double current = calculateCurrent(power, voltage, powerFactor);
        
        params.put("voltage", BigDecimal.valueOf(voltage).setScale(2, RoundingMode.HALF_UP));
        params.put("current", BigDecimal.valueOf(current).setScale(2, RoundingMode.HALF_UP));
        params.put("powerFactor", BigDecimal.valueOf(powerFactor).setScale(2, RoundingMode.HALF_UP));
        params.put("frequency", BigDecimal.valueOf(busFrequency).setScale(2, RoundingMode.HALF_UP));
        
        return params;
    }

    /**
     * 获取风电系统电气参数
     * @param power 输出功率 (kW)
     * @param systemId 系统ID
     * @return 电气参数 Map
     */
    public Map<String, BigDecimal> getWindElectricalParams(double power, long systemId) {
        Map<String, BigDecimal> params = new HashMap<>();
        
        // 风电机组功率因数
        double powerFactor = 0.95;
        double distance = 0.2 + (systemId % 2) * 0.1;
        
        double voltage = calculateDeviceVoltage(distance, power, powerFactor);
        double current = calculateCurrent(power, voltage, powerFactor);
        
        params.put("voltage", BigDecimal.valueOf(voltage).setScale(2, RoundingMode.HALF_UP));
        params.put("current", BigDecimal.valueOf(current).setScale(2, RoundingMode.HALF_UP));
        params.put("powerFactor", BigDecimal.valueOf(powerFactor).setScale(2, RoundingMode.HALF_UP));
        params.put("frequency", BigDecimal.valueOf(busFrequency).setScale(2, RoundingMode.HALF_UP));
        
        return params;
    }

    /**
     * 获取负载电气参数
     * @param power 负载功率 (kW)
     * @param loadType 负载类型
     * @param loadId 负载ID
     * @return 电气参数 Map
     */
    public Map<String, BigDecimal> getLoadElectricalParams(double power, String loadType, long loadId) {
        Map<String, BigDecimal> params = new HashMap<>();
        
        // 不同类型负载的功率因数
        double powerFactor;
        switch (loadType) {
            case "PRODUCTION":
                powerFactor = 0.85; // 工业负载
                break;
            case "OFFICE":
                powerFactor = 0.90; // 办公负载
                break;
            case "LIGHTING":
                powerFactor = 0.95; // 照明负载
                break;
            case "CHARGING":
                powerFactor = 0.98; // 充电桩
                break;
            default:
                powerFactor = 0.88;
        }
        
        double distance = 0.05 + (loadId % 5) * 0.02;
        double voltage = calculateDeviceVoltage(distance, -power, powerFactor); // 负载为负功率
        double current = calculateCurrent(power, voltage, powerFactor);
        
        params.put("voltage", BigDecimal.valueOf(voltage).setScale(2, RoundingMode.HALF_UP));
        params.put("current", BigDecimal.valueOf(current).setScale(2, RoundingMode.HALF_UP));
        params.put("powerFactor", BigDecimal.valueOf(powerFactor).setScale(2, RoundingMode.HALF_UP));
        params.put("frequency", BigDecimal.valueOf(busFrequency).setScale(2, RoundingMode.HALF_UP));
        
        return params;
    }

    /**
     * 获取储能系统电气参数
     * @param power 功率 (kW, 正为放电)
     * @param systemId 系统ID
     * @return 电气参数 Map
     */
    public Map<String, BigDecimal> getBatteryElectricalParams(double power, long systemId) {
        Map<String, BigDecimal> params = new HashMap<>();
        
        double powerFactor = 0.99; // 储能逆变器功率因数接近1
        double distance = 0.08 + (systemId % 2) * 0.04;
        
        double voltage = calculateDeviceVoltage(distance, power, powerFactor);
        double current = calculateCurrent(Math.abs(power), voltage, powerFactor);
        
        params.put("voltage", BigDecimal.valueOf(voltage).setScale(2, RoundingMode.HALF_UP));
        params.put("current", BigDecimal.valueOf(current).setScale(2, RoundingMode.HALF_UP));
        params.put("powerFactor", BigDecimal.valueOf(powerFactor).setScale(2, RoundingMode.HALF_UP));
        params.put("frequency", BigDecimal.valueOf(busFrequency).setScale(2, RoundingMode.HALF_UP));
        
        return params;
    }

    /**
     * 获取当前母线电压
     */
    public double getBusVoltage() {
        return busVoltage;
    }

    /**
     * 获取当前系统频率
     */
    public double getBusFrequency() {
        return busFrequency;
    }
    
    /**
     * 获取当前相角
     */
    public double getBusPhaseAngle() {
        return busPhaseAngle;
    }

    /**
     * 计算系统短路容量 (MVA)
     * Ssc = V² / Z
     */
    public double getShortCircuitCapacity() {
        double systemZ = TRANSFORMER_R * BASE_IMPEDANCE + TRANSFORMER_X * BASE_IMPEDANCE;
        return NOMINAL_VOLTAGE * NOMINAL_VOLTAGE / (systemZ * 1000000);
    }

    /**
     * 计算电压不平衡度 (%)
     * 基于IEEE标准定义
     */
    public double getVoltageUnbalance() {
        // 简化计算：基于功率不平衡和系统阻抗
        double impedanceEffect = Math.abs(totalActivePower) / BASE_POWER * TRANSFORMER_X;
        return clamp(impedanceEffect * 100, 0, 5);
    }
    
    /**
     * 计算系统阻尼比
     */
    public double getDampingRatio() {
        // 基于惯性常数和下垂系数估算
        return FREQ_DROOP_COEFF / (2 * Math.sqrt(INERTIA_CONSTANT));
    }
    
    /**
     * 获取系统稳定性指标
     */
    public Map<String, Object> getStabilityMetrics() {
        Map<String, Object> metrics = new HashMap<>();
        
        // 频率偏差
        double freqDeviation = Math.abs(busFrequency - NOMINAL_FREQUENCY);
        metrics.put("frequencyDeviation", BigDecimal.valueOf(freqDeviation).setScale(3, RoundingMode.HALF_UP));
        
        // 电压偏差
        double voltDeviation = Math.abs(busVoltage - NOMINAL_VOLTAGE) / NOMINAL_VOLTAGE * 100;
        metrics.put("voltageDeviation", BigDecimal.valueOf(voltDeviation).setScale(2, RoundingMode.HALF_UP));
        
        // 相角偏差
        metrics.put("phaseAngle", BigDecimal.valueOf(busPhaseAngle).setScale(2, RoundingMode.HALF_UP));
        
        // 功率不平衡
        metrics.put("powerImbalance", BigDecimal.valueOf(lastPowerImbalance).setScale(2, RoundingMode.HALF_UP));
        
        // 稳定性判断
        boolean isStable = freqDeviation < 0.5 && voltDeviation < 10 && Math.abs(busPhaseAngle) < 30;
        metrics.put("isStable", isStable);
        
        // 短路容量
        metrics.put("shortCircuitCapacity", BigDecimal.valueOf(getShortCircuitCapacity()).setScale(2, RoundingMode.HALF_UP));
        
        return metrics;
    }
}
