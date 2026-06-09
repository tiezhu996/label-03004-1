package com.microgrid.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 光伏发电精细化模拟模型
 * 
 * 实现单二极管等效电路模型 (Single-Diode Model)
 * 
 * 模型方程:
 * I = Iph - I0 * [exp((V + I*Rs)/(n*Vt)) - 1] - (V + I*Rs)/Rsh
 * 
 * 其中:
 * - Iph: 光生电流，与辐照度成正比
 * - I0: 二极管反向饱和电流
 * - Rs: 串联电阻
 * - Rsh: 并联电阻
 * - n: 二极管理想因子
 * - Vt: 热电压 = k*T/q
 */
@Slf4j
@Component
public class PvSimulationModel {

    // 物理常数
    private static final double BOLTZMANN = 1.380649e-23;  // 玻尔兹曼常数 (J/K)
    private static final double ELECTRON_CHARGE = 1.602176634e-19;  // 电子电荷 (C)
    
    // 标准测试条件 (STC)
    private static final double STC_IRRADIANCE = 1000.0;  // W/m²
    private static final double STC_TEMPERATURE = 25.0;   // °C
    private static final double NOCT = 45.0;              // 标称工作温度 (°C)
    
    // 典型单晶硅电池参数 (基于标准270W组件)
    private static final double VOC_STC = 38.5;           // 开路电压 (V)
    private static final double ISC_STC = 9.0;            // 短路电流 (A)
    private static final double VMP_STC = 31.5;           // 最大功率点电压 (V)
    private static final double IMP_STC = 8.57;           // 最大功率点电流 (A)
    private static final double TEMP_COEFF_VOC = -0.0032; // 开路电压温度系数 (%/°C)
    private static final double TEMP_COEFF_ISC = 0.0005;  // 短路电流温度系数 (%/°C)
    private static final double TEMP_COEFF_POWER = -0.004; // 功率温度系数 (%/°C)
    
    // 单二极管模型参数
    private static final double IDEALITY_FACTOR = 1.3;    // 二极管理想因子
    private static final double RS = 0.3;                 // 串联电阻 (Ω)
    private static final double RSH = 500.0;              // 并联电阻 (Ω)

    /**
     * 光伏模拟结果
     */
    public static class PvSimulationResult {
        public double power;          // 输出功率 (W)
        public double voltage;        // 工作电压 (V)
        public double current;        // 工作电流 (A)
        public double efficiency;     // 转换效率
        public double irradiance;     // 辐照度 (W/m²)
        public double cellTemperature; // 电池温度 (°C)
        public double ambientTemperature; // 环境温度 (°C)
        public double fillFactor;     // 填充因子
        public double performanceRatio; // 性能比
    }

    /**
     * 计算光伏组件输出
     * 
     * @param capacity 组件额定容量 (kW)
     * @param panelCount 组件数量
     * @param tiltAngle 倾斜角度 (度)
     * @param efficiency 组件效率
     * @param ambientTemp 环境温度 (°C)
     * @param irradiance 辐照度 (W/m²)，如果为null则自动计算
     * @return 模拟结果
     */
    public PvSimulationResult simulate(double capacity, int panelCount, 
                                       double tiltAngle, double efficiency,
                                       Double ambientTemp, Double irradiance) {
        PvSimulationResult result = new PvSimulationResult();
        
        // 1. 计算辐照度（如果未提供）
        if (irradiance == null) {
            irradiance = calculateIrradiance(tiltAngle);
        }
        result.irradiance = irradiance;
        
        // 2. 计算环境温度（如果未提供）
        if (ambientTemp == null) {
            ambientTemp = calculateAmbientTemperature();
        }
        result.ambientTemperature = ambientTemp;
        
        // 3. 计算电池温度 (基于NOCT模型)
        double cellTemp = calculateCellTemperature(ambientTemp, irradiance);
        result.cellTemperature = cellTemp;
        
        // 4. 计算温度修正后的电气参数
        double tempDiff = cellTemp - STC_TEMPERATURE;
        double vocT = VOC_STC * (1 + TEMP_COEFF_VOC * tempDiff);
        double iscT = ISC_STC * (1 + TEMP_COEFF_ISC * tempDiff) * (irradiance / STC_IRRADIANCE);
        
        // 5. 使用单二极管模型计算最大功率点
        double[] mpp = findMaximumPowerPoint(vocT, iscT, cellTemp, irradiance);
        double vmp = mpp[0];
        double imp = mpp[1];
        double pmp = mpp[2];
        
        // 6. 计算单个组件功率并扩展到整个阵列
        double panelPower = pmp;  // 单个组件功率 (W)
        double totalPower = panelPower * panelCount / 1000.0;  // 总功率 (kW)
        
        // 7. 应用系统效率（逆变器、线损等）
        double systemEfficiency = 0.96;  // 系统效率
        totalPower *= systemEfficiency;
        
        // 8. 限制在额定容量内
        totalPower = Math.min(totalPower, capacity);
        
        result.power = totalPower * 1000;  // 转换为W
        result.voltage = vmp;
        result.current = imp * panelCount;  // 并联后的总电流
        result.efficiency = efficiency * (1 + TEMP_COEFF_POWER * tempDiff);
        result.fillFactor = pmp / (vocT * iscT);
        result.performanceRatio = totalPower / (capacity * irradiance / STC_IRRADIANCE);
        
        return result;
    }

    /**
     * 使用单二极管模型寻找最大功率点 (MPP)
     * 
     * 采用牛顿-拉夫森迭代法求解
     */
    private double[] findMaximumPowerPoint(double voc, double isc, double cellTemp, double irradiance) {
        // 热电压
        double vt = BOLTZMANN * (cellTemp + 273.15) / ELECTRON_CHARGE;
        double nVt = IDEALITY_FACTOR * vt;
        
        // 光生电流（与辐照度成正比）
        double iph = isc;
        
        // 二极管反向饱和电流
        double i0 = isc / (Math.exp(voc / nVt) - 1);
        
        // 扫描电压找最大功率点
        double vmp = 0, imp = 0, pmp = 0;
        int steps = 100;
        
        for (int i = 0; i <= steps; i++) {
            double v = voc * i / steps;
            
            // 使用迭代法求解电流 (隐式方程)
            double current = solveCurrentEquation(v, iph, i0, nVt);
            double power = v * current;
            
            if (power > pmp) {
                pmp = power;
                vmp = v;
                imp = current;
            }
        }
        
        return new double[]{vmp, imp, pmp};
    }

    /**
     * 求解单二极管模型的电流方程
     * I = Iph - I0 * [exp((V + I*Rs)/(n*Vt)) - 1] - (V + I*Rs)/Rsh
     */
    private double solveCurrentEquation(double v, double iph, double i0, double nVt) {
        double current = iph;  // 初始猜测
        
        // 牛顿-拉夫森迭代
        for (int iter = 0; iter < 20; iter++) {
            double vd = v + current * RS;
            double expTerm = Math.exp(vd / nVt);
            
            // f(I) = Iph - I0*(exp((V+I*Rs)/nVt) - 1) - (V+I*Rs)/Rsh - I
            double f = iph - i0 * (expTerm - 1) - vd / RSH - current;
            
            // f'(I) = -I0*Rs/nVt*exp((V+I*Rs)/nVt) - Rs/Rsh - 1
            double df = -i0 * RS / nVt * expTerm - RS / RSH - 1;
            
            double delta = f / df;
            current = current - delta;
            
            if (Math.abs(delta) < 1e-6) break;
        }
        
        return Math.max(0, current);
    }

    /**
     * 计算电池温度 (NOCT模型)
     * Tcell = Tamb + (NOCT - 20) * G / 800
     */
    private double calculateCellTemperature(double ambientTemp, double irradiance) {
        return ambientTemp + (NOCT - 20) * irradiance / 800.0;
    }

    /**
     * 计算辐照度（基于太阳位置和时间）
     */
    public double calculateIrradiance(double tiltAngle) {
        LocalDateTime now = LocalDateTime.now();
        int hour = now.getHour();
        int minute = now.getMinute();
        int dayOfYear = now.getDayOfYear();
        
        // 太阳时角
        double hourAngle = (hour + minute / 60.0 - 12) * 15;  // 度
        
        // 太阳赤纬角 (简化公式)
        double declination = 23.45 * Math.sin(Math.toRadians(360.0 / 365 * (284 + dayOfYear)));
        
        // 假设纬度30度（中国南方典型值）
        double latitude = 30.0;
        
        // 太阳高度角
        double sinAltitude = Math.sin(Math.toRadians(latitude)) * Math.sin(Math.toRadians(declination))
                           + Math.cos(Math.toRadians(latitude)) * Math.cos(Math.toRadians(declination)) 
                           * Math.cos(Math.toRadians(hourAngle));
        double altitude = Math.toDegrees(Math.asin(sinAltitude));
        
        if (altitude <= 0) {
            return 0;  // 太阳在地平线以下
        }
        
        // 大气质量 (Air Mass)
        double airMass = 1 / sinAltitude;
        airMass = Math.min(airMass, 10);  // 限制最大值
        
        // 直接辐照度 (简化模型)
        double directIrradiance = 1367 * 0.7 * Math.pow(0.678, airMass);
        
        // 散射辐照度 (约为直接辐照的20%)
        double diffuseIrradiance = directIrradiance * 0.2;
        
        // 倾斜面辐照度
        double incidenceAngle = Math.abs(latitude - declination - tiltAngle);
        double tiltFactor = Math.cos(Math.toRadians(incidenceAngle));
        tiltFactor = Math.max(0, tiltFactor);
        
        double totalIrradiance = directIrradiance * tiltFactor + diffuseIrradiance;
        
        // 添加云量随机扰动
        double cloudFactor = 0.8 + Math.random() * 0.2;
        totalIrradiance *= cloudFactor;
        
        return Math.max(0, Math.min(1200, totalIrradiance));
    }

    /**
     * 计算环境温度（基于时间的日变化模型）
     */
    public double calculateAmbientTemperature() {
        int hour = LocalDateTime.now().getHour();
        
        // 日温度变化模型：最低温度在凌晨5点，最高温度在下午2点
        double minTemp = 18;
        double maxTemp = 32;
        double avgTemp = (minTemp + maxTemp) / 2;
        double amplitude = (maxTemp - minTemp) / 2;
        
        // 使用正弦函数模拟日变化
        double phase = (hour - 14) * Math.PI / 12;  // 14点为最高温
        double temp = avgTemp - amplitude * Math.cos(phase);
        
        // 添加随机扰动
        temp += (Math.random() - 0.5) * 2;
        
        return temp;
    }

    /**
     * 获取I-V曲线数据点（用于前端展示）
     */
    public Map<String, double[]> getIVCurve(double voc, double isc, double cellTemp) {
        double vt = BOLTZMANN * (cellTemp + 273.15) / ELECTRON_CHARGE;
        double nVt = IDEALITY_FACTOR * vt;
        double i0 = isc / (Math.exp(voc / nVt) - 1);
        
        int points = 50;
        double[] voltages = new double[points];
        double[] currents = new double[points];
        double[] powers = new double[points];
        
        for (int i = 0; i < points; i++) {
            double v = voc * i / (points - 1);
            double current = solveCurrentEquation(v, isc, i0, nVt);
            
            voltages[i] = v;
            currents[i] = current;
            powers[i] = v * current;
        }
        
        return Map.of(
            "voltage", voltages,
            "current", currents,
            "power", powers
        );
    }
}
