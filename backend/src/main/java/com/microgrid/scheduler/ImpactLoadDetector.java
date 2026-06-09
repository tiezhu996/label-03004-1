package com.microgrid.scheduler;

import com.microgrid.service.AlarmService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 冲击负载检测器
 * 负责检测和响应冲击负载
 * 从ControlLoopScheduler拆分出来，降低职责复杂度
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ImpactLoadDetector {

    private final AlarmService alarmService;
    private final PowerBalanceController powerBalanceController;

    // 冲击负载检测阈值
    private static final double IMPACT_DETECTION_THRESHOLD = 200.0; // kW/s 功率变化率
    private static final double MAX_IMPACT_RESPONSE = 500.0;        // 最大响应功率 (kW)
    private static final double SEVERE_IMPACT_THRESHOLD = 500.0;    // 严重冲击阈值 (kW/s)

    // 状态变量
    private double lastTotalLoad = 0;
    private long lastCheckTime = System.currentTimeMillis();
    private int consecutiveImpacts = 0;

    /**
     * 检测并响应冲击负载
     */
    public ImpactDetectionResult detectAndRespond(double currentLoad) {
        long now = System.currentTimeMillis();
        double deltaTime = (now - lastCheckTime) / 1000.0; // 秒

        ImpactDetectionResult result = new ImpactDetectionResult();

        if (deltaTime > 0) {
            double loadChangeRate = Math.abs(currentLoad - lastTotalLoad) / deltaTime;
            result.loadChangeRate = loadChangeRate;
            result.loadChange = currentLoad - lastTotalLoad;

            if (loadChangeRate > IMPACT_DETECTION_THRESHOLD) {
                result.impactDetected = true;
                consecutiveImpacts++;
                
                log.warn("检测到冲击负载! 功率变化率: {}kW/s, 连续冲击次数: {}", 
                    loadChangeRate, consecutiveImpacts);

                double impactPower = currentLoad - lastTotalLoad;
                
                if (impactPower > 0) {
                    // 负载突增，电池快速放电支撑
                    double responsePower = Math.min(impactPower, MAX_IMPACT_RESPONSE);
                    powerBalanceController.executeBatteryDischarge(responsePower);
                    result.responseAction = "BATTERY_DISCHARGE";
                    result.responsePower = responsePower;

                    // 生成告警
                    String alarmLevel = loadChangeRate > SEVERE_IMPACT_THRESHOLD ? "ERROR" : "WARNING";
                    alarmService.createAlarm(alarmLevel, "SYSTEM", null,
                        String.format("检测到冲击负载，功率变化率%.1fkW/s，已启动电池快速响应%.1fkW", 
                            loadChangeRate, responsePower));
                } else {
                    // 负载突降，可能需要吸收过剩功率
                    double absorbPower = Math.min(Math.abs(impactPower), MAX_IMPACT_RESPONSE);
                    powerBalanceController.executeBatteryCharge(absorbPower);
                    result.responseAction = "BATTERY_CHARGE";
                    result.responsePower = absorbPower;
                }

                // 检查是否频繁冲击
                if (consecutiveImpacts >= 3) {
                    alarmService.createAlarm("WARNING", "SYSTEM", null,
                        String.format("检测到频繁冲击负载(%d次)，建议检查大型设备启动情况", consecutiveImpacts));
                }
            } else {
                // 无冲击，重置计数
                if (consecutiveImpacts > 0) {
                    consecutiveImpacts = Math.max(0, consecutiveImpacts - 1);
                }
            }
        }

        lastTotalLoad = currentLoad;
        lastCheckTime = now;

        return result;
    }

    /**
     * 获取当前状态
     */
    public ImpactDetectorStatus getStatus() {
        return new ImpactDetectorStatus(lastTotalLoad, consecutiveImpacts, 
            IMPACT_DETECTION_THRESHOLD, MAX_IMPACT_RESPONSE);
    }

    /**
     * 重置检测器状态
     */
    public void reset() {
        lastTotalLoad = 0;
        lastCheckTime = System.currentTimeMillis();
        consecutiveImpacts = 0;
    }

    /**
     * 冲击检测结果
     */
    public static class ImpactDetectionResult {
        public boolean impactDetected = false;
        public double loadChangeRate = 0;
        public double loadChange = 0;
        public String responseAction = "NONE";
        public double responsePower = 0;
    }

    /**
     * 检测器状态
     */
    public static class ImpactDetectorStatus {
        public final double lastLoad;
        public final int consecutiveImpacts;
        public final double threshold;
        public final double maxResponse;

        public ImpactDetectorStatus(double lastLoad, int consecutiveImpacts, 
                                   double threshold, double maxResponse) {
            this.lastLoad = lastLoad;
            this.consecutiveImpacts = consecutiveImpacts;
            this.threshold = threshold;
            this.maxResponse = maxResponse;
        }
    }
}
