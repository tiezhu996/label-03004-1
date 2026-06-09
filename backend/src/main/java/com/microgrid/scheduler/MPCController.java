package com.microgrid.scheduler;

import com.microgrid.service.BatteryService;
import com.microgrid.service.GridExportService;
import com.microgrid.service.LoadService;
import com.microgrid.service.PvService;
import com.microgrid.service.WindService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/**
 * 模型预测控制器 (Model Predictive Control)
 * 
 * 实现滚动时域优化，通过预测未来状态并求解目标函数来确定最优控制序列
 * 
 * MPC核心原理：
 * 1. 建立系统状态空间模型: x(k+1) = A*x(k) + B*u(k)
 * 2. 定义预测时域N和控制时域M
 * 3. 构建目标函数: J = Σ(x'Qx + u'Ru) + x_N'Px_N
 * 4. 求解二次规划问题获得最优控制序列
 * 5. 执行第一个控制动作，滚动优化
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MPCController {

    private final BatteryService batteryService;
    private final PvService pvService;
    private final WindService windService;
    private final LoadService loadService;
    private final GridExportService gridExportService;
    private final PowerBalanceController powerBalanceController;

    // MPC参数
    private static final int PREDICTION_HORIZON = 24;  // 预测时域（小时）
    private static final int CONTROL_HORIZON = 12;     // 控制时域（小时）
    private static final double SAMPLE_TIME = 1.0;     // 采样时间（小时）
    
    // 权重矩阵参数
    private static final double WEIGHT_COST = 0.4;           // 成本权重
    private static final double WEIGHT_SOC_DEVIATION = 0.3;  // SOC偏差权重
    private static final double WEIGHT_GRID_EXCHANGE = 0.2;  // 电网交换权重
    private static final double WEIGHT_CONTROL_EFFORT = 0.1; // 控制量变化权重
    
    // 约束参数
    private static final double SOC_MIN = 0.1;
    private static final double SOC_MAX = 0.9;
    private static final double SOC_TARGET = 0.5;
    private static final double MAX_CHARGE_RATE = 0.25;    // 最大充电倍率 C/4
    private static final double MAX_DISCHARGE_RATE = 0.25; // 最大放电倍率 C/4

    /**
     * MPC状态向量
     * x = [SOC, P_grid, P_load]
     */
    public static class MPCState {
        public double soc;           // 储能SOC (0-1)
        public double gridPower;     // 电网交换功率 (kW, 正为购电)
        public double loadPower;     // 负载功率 (kW)
        public double pvPower;       // 光伏功率 (kW)
        public double windPower;     // 风电功率 (kW)
        public double batteryCapacity; // 电池容量 (kWh)
        
        public MPCState(double soc, double gridPower, double loadPower, 
                       double pvPower, double windPower, double batteryCapacity) {
            this.soc = soc;
            this.gridPower = gridPower;
            this.loadPower = loadPower;
            this.pvPower = pvPower;
            this.windPower = windPower;
            this.batteryCapacity = batteryCapacity;
        }
        
        public double[] toVector() {
            return new double[]{soc, gridPower, loadPower};
        }
    }

    /**
     * MPC控制输入
     * u = [P_battery] 储能充放电功率 (kW, 正为放电)
     */
    public static class MPCControl {
        public double batteryPower;  // 储能功率 (kW)
        
        public MPCControl(double batteryPower) {
            this.batteryPower = batteryPower;
        }
    }

    /**
     * MPC优化结果
     */
    public static class MPCResult {
        public double[] optimalControlSequence;  // 最优控制序列
        public double[][] predictedStates;       // 预测状态轨迹
        public double totalCost;                 // 总成本
        public double optimalBatteryPower;       // 当前最优控制量
        public String action;                    // 执行动作描述
        
        public MPCResult() {
            this.optimalControlSequence = new double[CONTROL_HORIZON];
            this.predictedStates = new double[PREDICTION_HORIZON][3];
        }
    }

    /**
     * 执行MPC优化控制
     */
    public MPCResult executeMPCOptimization() {
        // 1. 获取当前系统状态
        MPCState currentState = getCurrentState();
        
        // 2. 生成预测数据（负荷预测、发电预测、电价预测）
        double[] loadForecast = forecastLoad(PREDICTION_HORIZON);
        double[] pvForecast = forecastPV(PREDICTION_HORIZON);
        double[] windForecast = forecastWind(PREDICTION_HORIZON);
        double[] priceForecast = forecastPrice(PREDICTION_HORIZON);
        
        // 3. 求解MPC优化问题
        MPCResult result = solveMPCOptimization(currentState, loadForecast, 
                                                 pvForecast, windForecast, priceForecast);
        
        // 4. 执行第一个控制动作
        executeOptimalControl(result.optimalBatteryPower, currentState);
        
        log.info("MPC优化完成: 最优储能功率={}kW, 预测成本={}, 动作={}", 
                 String.format("%.2f", result.optimalBatteryPower),
                 String.format("%.2f", result.totalCost),
                 result.action);
        
        return result;
    }

    /**
     * 获取当前系统状态
     */
    private MPCState getCurrentState() {
        List<Map<String, Object>> batteryData = batteryService.getRealtimeData();
        double avgSoc = batteryData.stream()
            .mapToDouble(b -> ((BigDecimal) b.get("soc")).doubleValue() / 100.0)
            .average()
            .orElse(0.5);
        double totalCapacity = batteryData.stream()
            .mapToDouble(b -> ((BigDecimal) b.get("capacity")).doubleValue())
            .sum();
        
        double pvPower = pvService.getTotalPower().doubleValue();
        double windPower = windService.getTotalPower().doubleValue();
        double loadPower = loadService.getTotalPower().doubleValue();
        double gridPower = loadPower - pvPower - windPower;
        
        return new MPCState(avgSoc, gridPower, loadPower, pvPower, windPower, 
                           totalCapacity > 0 ? totalCapacity : 3000);
    }

    /**
     * 负荷预测（基于历史模式和时间特征）
     */
    private double[] forecastLoad(int horizon) {
        double[] forecast = new double[horizon];
        double baseLoad = loadService.getTotalPower().doubleValue();
        int currentHour = LocalTime.now().getHour();
        
        for (int i = 0; i < horizon; i++) {
            int hour = (currentHour + i) % 24;
            // 负荷日变化曲线（工业园区典型模式）
            double hourFactor = getLoadHourFactor(hour);
            // 添加随机扰动模拟预测不确定性
            double noise = 1.0 + (Math.random() - 0.5) * 0.1;
            forecast[i] = baseLoad * hourFactor * noise;
        }
        return forecast;
    }

    /**
     * 光伏发电预测（基于辐照度模型）
     */
    private double[] forecastPV(int horizon) {
        double[] forecast = new double[horizon];
        double peakPower = pvService.getTotalPower().doubleValue();
        int currentHour = LocalTime.now().getHour();
        
        for (int i = 0; i < horizon; i++) {
            int hour = (currentHour + i) % 24;
            // 光伏发电日变化曲线
            double hourFactor = getPVHourFactor(hour);
            double noise = 1.0 + (Math.random() - 0.5) * 0.15;
            forecast[i] = Math.max(0, peakPower * hourFactor * noise);
        }
        return forecast;
    }

    /**
     * 风电预测
     */
    private double[] forecastWind(int horizon) {
        double[] forecast = new double[horizon];
        double currentPower = windService.getTotalPower().doubleValue();
        
        for (int i = 0; i < horizon; i++) {
            // 风电波动较大，使用自回归模型
            double persistence = Math.pow(0.9, i);
            double noise = (Math.random() - 0.5) * 0.3;
            forecast[i] = Math.max(0, currentPower * persistence + currentPower * noise);
        }
        return forecast;
    }

    /**
     * 电价预测
     */
    private double[] forecastPrice(int horizon) {
        double[] forecast = new double[horizon];
        int currentHour = LocalTime.now().getHour();
        
        for (int i = 0; i < horizon; i++) {
            int hour = (currentHour + i) % 24;
            String period = gridExportService.getPricePeriod(hour);
            forecast[i] = gridExportService.getImportPrice(period);
        }
        return forecast;
    }

    /**
     * 求解MPC优化问题
     * 
     * 目标函数: min J = Σ[w1*cost + w2*(soc-soc_target)² + w3*grid² + w4*Δu²]
     * 
     * 约束条件:
     * - SOC_min ≤ SOC(k) ≤ SOC_max
     * - -P_max_discharge ≤ P_battery ≤ P_max_charge
     * - 功率平衡: P_pv + P_wind + P_battery + P_grid = P_load
     */
    private MPCResult solveMPCOptimization(MPCState state, double[] loadForecast,
                                           double[] pvForecast, double[] windForecast,
                                           double[] priceForecast) {
        MPCResult result = new MPCResult();
        
        double maxChargePower = state.batteryCapacity * MAX_CHARGE_RATE;
        double maxDischargePower = state.batteryCapacity * MAX_DISCHARGE_RATE;
        
        // 使用梯度下降法求解优化问题
        double[] controlSequence = new double[CONTROL_HORIZON];
        double[] socTrajectory = new double[PREDICTION_HORIZON];
        
        // 初始化控制序列（使用启发式初值）
        for (int i = 0; i < CONTROL_HORIZON; i++) {
            double netPower = pvForecast[i] + windForecast[i] - loadForecast[i];
            controlSequence[i] = -netPower * 0.5; // 初始猜测：补偿一半的功率不平衡
            controlSequence[i] = Math.max(-maxChargePower, Math.min(maxDischargePower, controlSequence[i]));
        }
        
        // 迭代优化
        double learningRate = 0.1;
        int maxIterations = 100;
        double prevCost = Double.MAX_VALUE;
        
        for (int iter = 0; iter < maxIterations; iter++) {
            // 计算当前控制序列的成本和梯度
            double[] gradient = new double[CONTROL_HORIZON];
            double totalCost = 0;
            double currentSoc = state.soc;
            
            for (int k = 0; k < PREDICTION_HORIZON; k++) {
                int controlIdx = Math.min(k, CONTROL_HORIZON - 1);
                double u = controlSequence[controlIdx];
                
                // 状态转移: SOC(k+1) = SOC(k) - P_battery * Δt / Capacity
                double efficiency = u > 0 ? 0.95 : 1.05; // 放电效率95%，充电效率95%
                double socChange = u * SAMPLE_TIME * efficiency / state.batteryCapacity;
                double nextSoc = currentSoc - socChange;
                
                // 应用SOC约束
                nextSoc = Math.max(SOC_MIN, Math.min(SOC_MAX, nextSoc));
                socTrajectory[k] = nextSoc;
                
                // 计算电网功率
                double gridPower = loadForecast[k] - pvForecast[k] - windForecast[k] - u;
                
                // 计算各项成本
                double costTerm = gridPower > 0 ? gridPower * priceForecast[k] : 
                                  gridPower * priceForecast[k] * 0.4; // 上网电价为购电的40%
                double socDeviationTerm = Math.pow(nextSoc - SOC_TARGET, 2) * 1000;
                double gridTerm = Math.pow(gridPower / 1000, 2) * 100;
                double controlTerm = k > 0 ? Math.pow(u - controlSequence[Math.min(k-1, CONTROL_HORIZON-1)], 2) * 0.01 : 0;
                
                double stepCost = WEIGHT_COST * costTerm + 
                                 WEIGHT_SOC_DEVIATION * socDeviationTerm +
                                 WEIGHT_GRID_EXCHANGE * gridTerm +
                                 WEIGHT_CONTROL_EFFORT * controlTerm;
                totalCost += stepCost;
                
                // 计算梯度（数值微分）
                if (k < CONTROL_HORIZON) {
                    double delta = 1.0;
                    controlSequence[k] += delta;
                    double costPlus = evaluateCost(state, controlSequence, loadForecast, 
                                                   pvForecast, windForecast, priceForecast);
                    controlSequence[k] -= 2 * delta;
                    double costMinus = evaluateCost(state, controlSequence, loadForecast,
                                                    pvForecast, windForecast, priceForecast);
                    controlSequence[k] += delta;
                    gradient[k] = (costPlus - costMinus) / (2 * delta);
                }
                
                currentSoc = nextSoc;
            }
            
            // 检查收敛
            if (Math.abs(totalCost - prevCost) < 0.01) {
                break;
            }
            prevCost = totalCost;
            
            // 梯度下降更新
            for (int k = 0; k < CONTROL_HORIZON; k++) {
                controlSequence[k] -= learningRate * gradient[k];
                // 应用控制约束
                controlSequence[k] = Math.max(-maxChargePower, Math.min(maxDischargePower, controlSequence[k]));
            }
        }
        
        // 填充结果
        result.optimalControlSequence = controlSequence;
        result.totalCost = prevCost;
        result.optimalBatteryPower = controlSequence[0];
        
        // 计算预测状态轨迹
        double currentSoc = state.soc;
        for (int k = 0; k < PREDICTION_HORIZON; k++) {
            int controlIdx = Math.min(k, CONTROL_HORIZON - 1);
            double u = controlSequence[controlIdx];
            double efficiency = u > 0 ? 0.95 : 1.05;
            currentSoc = currentSoc - u * SAMPLE_TIME * efficiency / state.batteryCapacity;
            currentSoc = Math.max(SOC_MIN, Math.min(SOC_MAX, currentSoc));
            
            double gridPower = loadForecast[k] - pvForecast[k] - windForecast[k] - u;
            result.predictedStates[k] = new double[]{currentSoc, gridPower, loadForecast[k]};
        }
        
        // 确定执行动作
        if (result.optimalBatteryPower > 10) {
            result.action = String.format("放电 %.1f kW", result.optimalBatteryPower);
        } else if (result.optimalBatteryPower < -10) {
            result.action = String.format("充电 %.1f kW", -result.optimalBatteryPower);
        } else {
            result.action = "待机";
        }
        
        return result;
    }

    /**
     * 评估给定控制序列的总成本
     */
    private double evaluateCost(MPCState state, double[] controlSequence,
                                double[] loadForecast, double[] pvForecast,
                                double[] windForecast, double[] priceForecast) {
        double totalCost = 0;
        double currentSoc = state.soc;
        
        for (int k = 0; k < PREDICTION_HORIZON; k++) {
            int controlIdx = Math.min(k, CONTROL_HORIZON - 1);
            double u = controlSequence[controlIdx];
            
            double efficiency = u > 0 ? 0.95 : 1.05;
            double nextSoc = currentSoc - u * SAMPLE_TIME * efficiency / state.batteryCapacity;
            nextSoc = Math.max(SOC_MIN, Math.min(SOC_MAX, nextSoc));
            
            double gridPower = loadForecast[k] - pvForecast[k] - windForecast[k] - u;
            
            double costTerm = gridPower > 0 ? gridPower * priceForecast[k] : 
                              gridPower * priceForecast[k] * 0.4;
            double socDeviationTerm = Math.pow(nextSoc - SOC_TARGET, 2) * 1000;
            double gridTerm = Math.pow(gridPower / 1000, 2) * 100;
            
            totalCost += WEIGHT_COST * costTerm + 
                        WEIGHT_SOC_DEVIATION * socDeviationTerm +
                        WEIGHT_GRID_EXCHANGE * gridTerm;
            
            currentSoc = nextSoc;
        }
        
        return totalCost;
    }

    /**
     * 执行最优控制动作
     */
    private void executeOptimalControl(double optimalPower, MPCState state) {
        if (optimalPower > 10) {
            // 放电
            powerBalanceController.executeBatteryDischarge(optimalPower);
        } else if (optimalPower < -10) {
            // 充电
            powerBalanceController.executeBatteryCharge(-optimalPower);
        }
        // 否则保持待机
    }

    /**
     * 负荷小时因子（工业园区典型曲线）
     */
    private double getLoadHourFactor(int hour) {
        // 工业园区负荷曲线：白天高，夜间低
        double[] factors = {
            0.6, 0.55, 0.5, 0.5, 0.55, 0.6,   // 0-5点
            0.7, 0.85, 1.0, 1.0, 1.0, 0.95,   // 6-11点
            0.85, 1.0, 1.0, 1.0, 1.0, 0.95,   // 12-17点
            0.85, 0.8, 0.75, 0.7, 0.65, 0.6   // 18-23点
        };
        return factors[hour];
    }

    /**
     * 光伏小时因子
     */
    private double getPVHourFactor(int hour) {
        // 光伏发电曲线：正午最高
        if (hour < 6 || hour > 18) return 0;
        double peakHour = 12.0;
        double sigma = 3.0;
        return Math.exp(-Math.pow(hour - peakHour, 2) / (2 * sigma * sigma));
    }

    /**
     * 获取MPC状态信息（供前端展示）
     */
    public Map<String, Object> getMPCStatus() {
        MPCState state = getCurrentState();
        
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("predictionHorizon", PREDICTION_HORIZON);
        status.put("controlHorizon", CONTROL_HORIZON);
        status.put("sampleTime", SAMPLE_TIME);
        status.put("currentSOC", state.soc * 100);
        status.put("currentGridPower", state.gridPower);
        status.put("weights", Map.of(
            "cost", WEIGHT_COST,
            "socDeviation", WEIGHT_SOC_DEVIATION,
            "gridExchange", WEIGHT_GRID_EXCHANGE,
            "controlEffort", WEIGHT_CONTROL_EFFORT
        ));
        status.put("constraints", Map.of(
            "socMin", SOC_MIN * 100,
            "socMax", SOC_MAX * 100,
            "socTarget", SOC_TARGET * 100,
            "maxChargeRate", MAX_CHARGE_RATE,
            "maxDischargeRate", MAX_DISCHARGE_RATE
        ));
        
        return status;
    }

    /**
     * 获取预测结果（供前端展示）
     */
    public Map<String, Object> getPredictionResults() {
        double[] loadForecast = forecastLoad(PREDICTION_HORIZON);
        double[] pvForecast = forecastPV(PREDICTION_HORIZON);
        double[] windForecast = forecastWind(PREDICTION_HORIZON);
        double[] priceForecast = forecastPrice(PREDICTION_HORIZON);
        
        List<Map<String, Object>> predictions = new ArrayList<>();
        int currentHour = LocalTime.now().getHour();
        
        for (int i = 0; i < PREDICTION_HORIZON; i++) {
            int hour = (currentHour + i) % 24;
            predictions.add(Map.of(
                "hour", hour,
                "load", Math.round(loadForecast[i] * 10) / 10.0,
                "pv", Math.round(pvForecast[i] * 10) / 10.0,
                "wind", Math.round(windForecast[i] * 10) / 10.0,
                "price", priceForecast[i],
                "netPower", Math.round((pvForecast[i] + windForecast[i] - loadForecast[i]) * 10) / 10.0
            ));
        }
        
        return Map.of(
            "horizon", PREDICTION_HORIZON,
            "predictions", predictions
        );
    }
}
