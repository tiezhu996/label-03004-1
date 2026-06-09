package com.microgrid.service;

import com.microgrid.entity.GridStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 电网保护服务
 * 实现并网保护、同步检测、反孤岛保护等关键机制
 * 符合GB/T 19964-2012《光伏发电站接入电力系统技术规定》
 * 符合GB/T 19963-2011《风电场接入电力系统技术规定》
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GridProtectionService {

    private final AlarmService alarmService;
    private final GridService gridService;

    // ==================== 并网保护参数（符合国标要求）====================
    
    // 电压保护阈值（标幺值，基准380V）
    private static final double VOLTAGE_HIGH_TRIP = 1.10;      // 过电压跳闸 110%
    private static final double VOLTAGE_HIGH_WARN = 1.05;      // 过电压告警 105%
    private static final double VOLTAGE_LOW_WARN = 0.95;       // 欠电压告警 95%
    private static final double VOLTAGE_LOW_TRIP = 0.85;       // 欠电压跳闸 85%
    private static final double VOLTAGE_SEVERE_LOW = 0.50;     // 严重欠压 50%
    
    // 频率保护阈值（Hz）
    private static final double FREQ_HIGH_TRIP = 50.5;         // 过频跳闸
    private static final double FREQ_HIGH_WARN = 50.2;         // 过频告警
    private static final double FREQ_LOW_WARN = 49.8;          // 欠频告警
    private static final double FREQ_LOW_TRIP = 49.5;          // 欠频跳闸
    private static final double FREQ_SEVERE_LOW = 48.0;        // 严重欠频
    
    // 同步并网参数
    private static final double SYNC_VOLTAGE_DIFF = 0.10;      // 电压差限值 10%
    private static final double SYNC_FREQ_DIFF = 0.5;          // 频率差限值 0.5Hz
    private static final double SYNC_PHASE_DIFF = 10.0;        // 相角差限值 10°
    
    // 反孤岛保护参数
    private static final double ANTI_ISLAND_FREQ_SHIFT = 0.5;  // 频率偏移检测阈值
    private static final double ANTI_ISLAND_VOLTAGE_SHIFT = 0.05; // 电压偏移检测阈值
    private static final long ANTI_ISLAND_DETECT_TIME = 2000;  // 检测时间(ms)
    
    // 保护动作延时（ms）
    private static final long TRIP_DELAY_INSTANT = 100;        // 瞬时跳闸
    private static final long TRIP_DELAY_SHORT = 500;          // 短延时
    private static final long TRIP_DELAY_LONG = 2000;          // 长延时
    
    // 状态变量
    private volatile boolean protectionEnabled = true;
    private volatile LocalDateTime lastTripTime = null;
    private volatile String lastTripReason = null;
    private volatile int tripCount = 0;

    /**
     * 并网保护检测结果
     */
    public static class ProtectionResult {
        public boolean tripRequired = false;
        public boolean warningRequired = false;
        public String protectionType = "NONE";
        public String reason = "";
        public long tripDelay = 0;
        public Map<String, Object> details = new HashMap<>();
    }

    /**
     * 执行并网保护检测
     * @param gridStatus 当前电网状态
     * @return 保护检测结果
     */
    public ProtectionResult checkProtection(GridStatus gridStatus) {
        if (!protectionEnabled) {
            return new ProtectionResult();
        }

        ProtectionResult result = new ProtectionResult();
        
        // 1. 电压保护检测
        checkVoltageProtection(gridStatus, result);
        if (result.tripRequired) return result;
        
        // 2. 频率保护检测
        checkFrequencyProtection(gridStatus, result);
        if (result.tripRequired) return result;
        
        // 3. 反孤岛保护检测
        checkAntiIslandProtection(gridStatus, result);
        
        return result;
    }

    /**
     * 电压保护检测
     */
    private void checkVoltageProtection(GridStatus gridStatus, ProtectionResult result) {
        BigDecimal voltage = gridStatus.getVoltage();
        if (voltage == null) return;
        
        double voltagePu = voltage.doubleValue() / 380.0; // 标幺值
        result.details.put("voltagePu", voltagePu);
        
        if (voltagePu >= VOLTAGE_HIGH_TRIP) {
            result.tripRequired = true;
            result.protectionType = "OVERVOLTAGE_TRIP";
            result.reason = String.format("过电压保护动作: %.1f%% > %.1f%%", voltagePu * 100, VOLTAGE_HIGH_TRIP * 100);
            result.tripDelay = TRIP_DELAY_SHORT;
            log.error("过电压保护触发: voltage={}V, pu={}", voltage, voltagePu);
        } else if (voltagePu <= VOLTAGE_SEVERE_LOW) {
            result.tripRequired = true;
            result.protectionType = "SEVERE_UNDERVOLTAGE_TRIP";
            result.reason = String.format("严重欠压保护动作: %.1f%% < %.1f%%", voltagePu * 100, VOLTAGE_SEVERE_LOW * 100);
            result.tripDelay = TRIP_DELAY_INSTANT;
            log.error("严重欠压保护触发: voltage={}V, pu={}", voltage, voltagePu);
        } else if (voltagePu <= VOLTAGE_LOW_TRIP) {
            result.tripRequired = true;
            result.protectionType = "UNDERVOLTAGE_TRIP";
            result.reason = String.format("欠电压保护动作: %.1f%% < %.1f%%", voltagePu * 100, VOLTAGE_LOW_TRIP * 100);
            result.tripDelay = TRIP_DELAY_LONG;
            log.error("欠电压保护触发: voltage={}V, pu={}", voltage, voltagePu);
        } else if (voltagePu >= VOLTAGE_HIGH_WARN) {
            result.warningRequired = true;
            result.protectionType = "OVERVOLTAGE_WARN";
            result.reason = String.format("过电压告警: %.1f%% > %.1f%%", voltagePu * 100, VOLTAGE_HIGH_WARN * 100);
            log.warn("过电压告警: voltage={}V, pu={}", voltage, voltagePu);
        } else if (voltagePu <= VOLTAGE_LOW_WARN) {
            result.warningRequired = true;
            result.protectionType = "UNDERVOLTAGE_WARN";
            result.reason = String.format("欠电压告警: %.1f%% < %.1f%%", voltagePu * 100, VOLTAGE_LOW_WARN * 100);
            log.warn("欠电压告警: voltage={}V, pu={}", voltage, voltagePu);
        }
    }

    /**
     * 频率保护检测
     */
    private void checkFrequencyProtection(GridStatus gridStatus, ProtectionResult result) {
        BigDecimal frequency = gridStatus.getFrequency();
        if (frequency == null) return;
        
        double freq = frequency.doubleValue();
        result.details.put("frequency", freq);
        
        if (freq >= FREQ_HIGH_TRIP) {
            result.tripRequired = true;
            result.protectionType = "OVERFREQUENCY_TRIP";
            result.reason = String.format("过频保护动作: %.2fHz > %.2fHz", freq, FREQ_HIGH_TRIP);
            result.tripDelay = TRIP_DELAY_SHORT;
            log.error("过频保护触发: frequency={}Hz", freq);
        } else if (freq <= FREQ_SEVERE_LOW) {
            result.tripRequired = true;
            result.protectionType = "SEVERE_UNDERFREQUENCY_TRIP";
            result.reason = String.format("严重欠频保护动作: %.2fHz < %.2fHz", freq, FREQ_SEVERE_LOW);
            result.tripDelay = TRIP_DELAY_INSTANT;
            log.error("严重欠频保护触发: frequency={}Hz", freq);
        } else if (freq <= FREQ_LOW_TRIP) {
            result.tripRequired = true;
            result.protectionType = "UNDERFREQUENCY_TRIP";
            result.reason = String.format("欠频保护动作: %.2fHz < %.2fHz", freq, FREQ_LOW_TRIP);
            result.tripDelay = TRIP_DELAY_LONG;
            log.error("欠频保护触发: frequency={}Hz", freq);
        } else if (freq >= FREQ_HIGH_WARN) {
            result.warningRequired = true;
            result.protectionType = "OVERFREQUENCY_WARN";
            result.reason = String.format("过频告警: %.2fHz > %.2fHz", freq, FREQ_HIGH_WARN);
            log.warn("过频告警: frequency={}Hz", freq);
        } else if (freq <= FREQ_LOW_WARN) {
            result.warningRequired = true;
            result.protectionType = "UNDERFREQUENCY_WARN";
            result.reason = String.format("欠频告警: %.2fHz < %.2fHz", freq, FREQ_LOW_WARN);
            log.warn("欠频告警: frequency={}Hz", freq);
        }
    }

    /**
     * 反孤岛保护检测
     * 采用被动式检测方法：频率偏移法 + 电压偏移法
     */
    private void checkAntiIslandProtection(GridStatus gridStatus, ProtectionResult result) {
        if (!"GRID_CONNECTED".equals(gridStatus.getMode())) {
            return; // 仅在并网模式下检测
        }
        
        BigDecimal frequency = gridStatus.getFrequency();
        BigDecimal voltage = gridStatus.getVoltage();
        
        if (frequency == null || voltage == null) return;
        
        double freqDeviation = Math.abs(frequency.doubleValue() - 50.0);
        double voltageDeviation = Math.abs(voltage.doubleValue() / 380.0 - 1.0);
        
        result.details.put("freqDeviation", freqDeviation);
        result.details.put("voltageDeviation", voltageDeviation);
        
        // 同时检测到频率和电压异常偏移，可能为孤岛状态
        if (freqDeviation > ANTI_ISLAND_FREQ_SHIFT && voltageDeviation > ANTI_ISLAND_VOLTAGE_SHIFT) {
            result.warningRequired = true;
            result.protectionType = "ANTI_ISLAND_DETECT";
            result.reason = String.format("疑似孤岛状态检测: 频率偏移%.2fHz, 电压偏移%.1f%%", 
                freqDeviation, voltageDeviation * 100);
            log.warn("反孤岛保护检测到异常: freqDev={}, voltageDev={}", freqDeviation, voltageDeviation);
            
            // 创建告警
            alarmService.createAlarm("WARNING", "GRID", null, result.reason);
        }
    }

    /**
     * 同步并网检测
     * 检查是否满足并网条件
     * @param microgridVoltage 微网侧电压
     * @param microgridFreq 微网侧频率
     * @param microgridPhase 微网侧相角
     * @param gridVoltage 电网侧电压
     * @param gridFreq 电网侧频率
     * @param gridPhase 电网侧相角
     * @return 同步检测结果
     */
    public SyncCheckResult checkSynchronization(
            double microgridVoltage, double microgridFreq, double microgridPhase,
            double gridVoltage, double gridFreq, double gridPhase) {
        
        SyncCheckResult result = new SyncCheckResult();
        
        // 电压差检测
        double voltageDiff = Math.abs(microgridVoltage - gridVoltage) / gridVoltage;
        result.voltageDiff = voltageDiff;
        result.voltageOk = voltageDiff <= SYNC_VOLTAGE_DIFF;
        
        // 频率差检测
        double freqDiff = Math.abs(microgridFreq - gridFreq);
        result.freqDiff = freqDiff;
        result.freqOk = freqDiff <= SYNC_FREQ_DIFF;
        
        // 相角差检测
        double phaseDiff = Math.abs(microgridPhase - gridPhase);
        if (phaseDiff > 180) phaseDiff = 360 - phaseDiff;
        result.phaseDiff = phaseDiff;
        result.phaseOk = phaseDiff <= SYNC_PHASE_DIFF;
        
        // 综合判断
        result.syncReady = result.voltageOk && result.freqOk && result.phaseOk;
        
        if (!result.syncReady) {
            StringBuilder reason = new StringBuilder("并网条件不满足: ");
            if (!result.voltageOk) reason.append(String.format("电压差%.1f%%(限值%.1f%%) ", voltageDiff * 100, SYNC_VOLTAGE_DIFF * 100));
            if (!result.freqOk) reason.append(String.format("频率差%.2fHz(限值%.2fHz) ", freqDiff, SYNC_FREQ_DIFF));
            if (!result.phaseOk) reason.append(String.format("相角差%.1f°(限值%.1f°)", phaseDiff, SYNC_PHASE_DIFF));
            result.reason = reason.toString();
            log.info("同步检测未通过: {}", result.reason);
        } else {
            result.reason = "并网条件满足，可以执行并网操作";
            log.info("同步检测通过，可以并网");
        }
        
        return result;
    }

    /**
     * 执行保护跳闸动作
     */
    public void executeTrip(ProtectionResult protectionResult) {
        if (!protectionResult.tripRequired) return;
        
        log.error("执行保护跳闸: type={}, reason={}", 
            protectionResult.protectionType, protectionResult.reason);
        
        // 记录跳闸信息
        lastTripTime = LocalDateTime.now();
        lastTripReason = protectionResult.reason;
        tripCount++;
        
        // 创建告警
        alarmService.createAlarm("ERROR", "GRID", null, 
            "保护跳闸: " + protectionResult.reason);
        
        // 执行离网切换
        gridService.switchMode("ISLANDED");
    }

    /**
     * 获取保护状态
     */
    public Map<String, Object> getProtectionStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("protectionEnabled", protectionEnabled);
        status.put("lastTripTime", lastTripTime);
        status.put("lastTripReason", lastTripReason);
        status.put("tripCount", tripCount);
        status.put("voltageProtection", Map.of(
            "highTrip", VOLTAGE_HIGH_TRIP * 380,
            "highWarn", VOLTAGE_HIGH_WARN * 380,
            "lowWarn", VOLTAGE_LOW_WARN * 380,
            "lowTrip", VOLTAGE_LOW_TRIP * 380
        ));
        status.put("frequencyProtection", Map.of(
            "highTrip", FREQ_HIGH_TRIP,
            "highWarn", FREQ_HIGH_WARN,
            "lowWarn", FREQ_LOW_WARN,
            "lowTrip", FREQ_LOW_TRIP
        ));
        return status;
    }

    /**
     * 启用/禁用保护
     */
    public void setProtectionEnabled(boolean enabled) {
        this.protectionEnabled = enabled;
        log.info("并网保护状态变更: enabled={}", enabled);
    }

    /**
     * 同步检测结果
     */
    public static class SyncCheckResult {
        public boolean syncReady = false;
        public boolean voltageOk = false;
        public boolean freqOk = false;
        public boolean phaseOk = false;
        public double voltageDiff = 0;
        public double freqDiff = 0;
        public double phaseDiff = 0;
        public String reason = "";
    }
}
