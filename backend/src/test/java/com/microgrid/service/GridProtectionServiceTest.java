package com.microgrid.service;

import com.microgrid.entity.GridStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("电网保护服务测试")
class GridProtectionServiceTest {

    @Mock
    private AlarmService alarmService;

    @Mock
    private GridService gridService;

    private GridProtectionService gridProtectionService;

    @BeforeEach
    void setUp() {
        gridProtectionService = new GridProtectionService(alarmService, gridService);
    }

    @Test
    @DisplayName("正常电压范围内不触发保护")
    void testNormalVoltageNoProtection() {
        GridStatus gridStatus = createGridStatus(380.0, 50.0, "GRID_CONNECTED");
        
        GridProtectionService.ProtectionResult result = gridProtectionService.checkProtection(gridStatus);
        
        assertFalse(result.tripRequired);
        assertFalse(result.warningRequired);
        assertEquals("NONE", result.protectionType);
    }

    @Test
    @DisplayName("过电压告警触发")
    void testOvervoltageWarning() {
        // 105% * 380 = 399V
        GridStatus gridStatus = createGridStatus(400.0, 50.0, "GRID_CONNECTED");
        
        GridProtectionService.ProtectionResult result = gridProtectionService.checkProtection(gridStatus);
        
        assertFalse(result.tripRequired);
        assertTrue(result.warningRequired);
        assertEquals("OVERVOLTAGE_WARN", result.protectionType);
    }

    @Test
    @DisplayName("过电压跳闸触发")
    void testOvervoltageTrip() {
        // 110% * 380 = 418V
        GridStatus gridStatus = createGridStatus(420.0, 50.0, "GRID_CONNECTED");
        
        GridProtectionService.ProtectionResult result = gridProtectionService.checkProtection(gridStatus);
        
        assertTrue(result.tripRequired);
        assertEquals("OVERVOLTAGE_TRIP", result.protectionType);
        assertTrue(result.tripDelay > 0);
    }

    @Test
    @DisplayName("欠电压告警触发")
    void testUndervoltageWarning() {
        // 95% * 380 = 361V
        GridStatus gridStatus = createGridStatus(360.0, 50.0, "GRID_CONNECTED");
        
        GridProtectionService.ProtectionResult result = gridProtectionService.checkProtection(gridStatus);
        
        assertFalse(result.tripRequired);
        assertTrue(result.warningRequired);
        assertEquals("UNDERVOLTAGE_WARN", result.protectionType);
    }

    @Test
    @DisplayName("欠电压跳闸触发")
    void testUndervoltageTrip() {
        // 85% * 380 = 323V
        GridStatus gridStatus = createGridStatus(320.0, 50.0, "GRID_CONNECTED");
        
        GridProtectionService.ProtectionResult result = gridProtectionService.checkProtection(gridStatus);
        
        assertTrue(result.tripRequired);
        assertEquals("UNDERVOLTAGE_TRIP", result.protectionType);
    }

    @Test
    @DisplayName("严重欠电压瞬时跳闸")
    void testSevereUndervoltageTrip() {
        // 50% * 380 = 190V
        GridStatus gridStatus = createGridStatus(180.0, 50.0, "GRID_CONNECTED");
        
        GridProtectionService.ProtectionResult result = gridProtectionService.checkProtection(gridStatus);
        
        assertTrue(result.tripRequired);
        assertEquals("SEVERE_UNDERVOLTAGE_TRIP", result.protectionType);
        assertEquals(100, result.tripDelay); // 瞬时跳闸
    }

    @Test
    @DisplayName("过频告警触发")
    void testOverfrequencyWarning() {
        GridStatus gridStatus = createGridStatus(380.0, 50.3, "GRID_CONNECTED");
        
        GridProtectionService.ProtectionResult result = gridProtectionService.checkProtection(gridStatus);
        
        assertFalse(result.tripRequired);
        assertTrue(result.warningRequired);
        assertEquals("OVERFREQUENCY_WARN", result.protectionType);
    }

    @Test
    @DisplayName("过频跳闸触发")
    void testOverfrequencyTrip() {
        GridStatus gridStatus = createGridStatus(380.0, 50.6, "GRID_CONNECTED");
        
        GridProtectionService.ProtectionResult result = gridProtectionService.checkProtection(gridStatus);
        
        assertTrue(result.tripRequired);
        assertEquals("OVERFREQUENCY_TRIP", result.protectionType);
    }

    @Test
    @DisplayName("欠频告警触发")
    void testUnderfrequencyWarning() {
        GridStatus gridStatus = createGridStatus(380.0, 49.7, "GRID_CONNECTED");
        
        GridProtectionService.ProtectionResult result = gridProtectionService.checkProtection(gridStatus);
        
        assertFalse(result.tripRequired);
        assertTrue(result.warningRequired);
        assertEquals("UNDERFREQUENCY_WARN", result.protectionType);
    }

    @Test
    @DisplayName("欠频跳闸触发")
    void testUnderfrequencyTrip() {
        GridStatus gridStatus = createGridStatus(380.0, 49.4, "GRID_CONNECTED");
        
        GridProtectionService.ProtectionResult result = gridProtectionService.checkProtection(gridStatus);
        
        assertTrue(result.tripRequired);
        assertEquals("UNDERFREQUENCY_TRIP", result.protectionType);
    }

    @Test
    @DisplayName("严重欠频瞬时跳闸")
    void testSevereUnderfrequencyTrip() {
        GridStatus gridStatus = createGridStatus(380.0, 47.5, "GRID_CONNECTED");
        
        GridProtectionService.ProtectionResult result = gridProtectionService.checkProtection(gridStatus);
        
        assertTrue(result.tripRequired);
        assertEquals("SEVERE_UNDERFREQUENCY_TRIP", result.protectionType);
        assertEquals(100, result.tripDelay); // 瞬时跳闸
    }

    @Test
    @DisplayName("同步并网检测-条件满足")
    void testSynchronizationCheckPass() {
        GridProtectionService.SyncCheckResult result = gridProtectionService.checkSynchronization(
            380.0, 50.0, 0.0,  // 微网侧
            380.0, 50.0, 0.0   // 电网侧
        );
        
        assertTrue(result.syncReady);
        assertTrue(result.voltageOk);
        assertTrue(result.freqOk);
        assertTrue(result.phaseOk);
    }

    @Test
    @DisplayName("同步并网检测-电压差过大")
    void testSynchronizationCheckVoltageFail() {
        GridProtectionService.SyncCheckResult result = gridProtectionService.checkSynchronization(
            340.0, 50.0, 0.0,  // 微网侧电压偏低
            380.0, 50.0, 0.0   // 电网侧
        );
        
        assertFalse(result.syncReady);
        assertFalse(result.voltageOk);
        assertTrue(result.voltageDiff > 0.10);
    }

    @Test
    @DisplayName("同步并网检测-频率差过大")
    void testSynchronizationCheckFreqFail() {
        GridProtectionService.SyncCheckResult result = gridProtectionService.checkSynchronization(
            380.0, 49.0, 0.0,  // 微网侧频率偏低
            380.0, 50.0, 0.0   // 电网侧
        );
        
        assertFalse(result.syncReady);
        assertFalse(result.freqOk);
        assertTrue(result.freqDiff > 0.5);
    }

    @Test
    @DisplayName("同步并网检测-相角差过大")
    void testSynchronizationCheckPhaseFail() {
        GridProtectionService.SyncCheckResult result = gridProtectionService.checkSynchronization(
            380.0, 50.0, 15.0,  // 微网侧相角偏大
            380.0, 50.0, 0.0    // 电网侧
        );
        
        assertFalse(result.syncReady);
        assertFalse(result.phaseOk);
        assertTrue(result.phaseDiff > 10.0);
    }

    @Test
    @DisplayName("执行保护跳闸动作")
    void testExecuteTrip() {
        GridProtectionService.ProtectionResult protectionResult = new GridProtectionService.ProtectionResult();
        protectionResult.tripRequired = true;
        protectionResult.protectionType = "OVERVOLTAGE_TRIP";
        protectionResult.reason = "过电压保护动作";
        
        gridProtectionService.executeTrip(protectionResult);
        
        verify(alarmService).createAlarm(eq("ERROR"), eq("GRID"), any(), anyString());
        verify(gridService).switchMode("ISLANDED");
    }

    @Test
    @DisplayName("不需要跳闸时不执行动作")
    void testNoTripWhenNotRequired() {
        GridProtectionService.ProtectionResult protectionResult = new GridProtectionService.ProtectionResult();
        protectionResult.tripRequired = false;
        
        gridProtectionService.executeTrip(protectionResult);
        
        verify(alarmService, never()).createAlarm(anyString(), anyString(), any(), anyString());
        verify(gridService, never()).switchMode(anyString());
    }

    @Test
    @DisplayName("获取保护状态")
    void testGetProtectionStatus() {
        Map<String, Object> status = gridProtectionService.getProtectionStatus();
        
        assertNotNull(status);
        assertTrue((Boolean) status.get("protectionEnabled"));
        assertEquals(0, status.get("tripCount"));
        assertNotNull(status.get("voltageProtection"));
        assertNotNull(status.get("frequencyProtection"));
    }

    @Test
    @DisplayName("禁用保护后不触发检测")
    void testProtectionDisabled() {
        gridProtectionService.setProtectionEnabled(false);
        
        GridStatus gridStatus = createGridStatus(420.0, 50.0, "GRID_CONNECTED"); // 过电压
        GridProtectionService.ProtectionResult result = gridProtectionService.checkProtection(gridStatus);
        
        assertFalse(result.tripRequired);
        assertFalse(result.warningRequired);
        assertEquals("NONE", result.protectionType);
    }

    @Test
    @DisplayName("反孤岛保护检测")
    void testAntiIslandDetection() {
        // 同时存在频率和电压偏移
        GridStatus gridStatus = createGridStatus(400.0, 50.6, "GRID_CONNECTED");
        
        GridProtectionService.ProtectionResult result = gridProtectionService.checkProtection(gridStatus);
        
        // 过频跳闸优先级更高
        assertTrue(result.tripRequired);
        assertEquals("OVERFREQUENCY_TRIP", result.protectionType);
    }

    private GridStatus createGridStatus(double voltage, double frequency, String mode) {
        GridStatus gridStatus = new GridStatus();
        gridStatus.setVoltage(BigDecimal.valueOf(voltage));
        gridStatus.setFrequency(BigDecimal.valueOf(frequency));
        gridStatus.setMode(mode);
        gridStatus.setPhaseAngle(BigDecimal.ZERO);
        return gridStatus;
    }
}
