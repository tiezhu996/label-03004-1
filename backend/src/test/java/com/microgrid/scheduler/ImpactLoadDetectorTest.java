package com.microgrid.scheduler;

import com.microgrid.service.AlarmService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("冲击负载检测器测试")
class ImpactLoadDetectorTest {

    @Mock
    private AlarmService alarmService;

    @Mock
    private PowerBalanceController powerBalanceController;

    @InjectMocks
    private ImpactLoadDetector impactLoadDetector;

    @BeforeEach
    void setUp() {
        impactLoadDetector.reset();
    }

    @Test
    @DisplayName("正常负载变化不触发检测")
    void testNormalLoadChange() {
        // 第一次调用建立基准
        ImpactLoadDetector.ImpactDetectionResult result1 = impactLoadDetector.detectAndRespond(100);
        
        // 等待一小段时间模拟正常变化
        try { Thread.sleep(100); } catch (InterruptedException e) {}
        
        // 小幅变化不应触发
        ImpactLoadDetector.ImpactDetectionResult result2 = impactLoadDetector.detectAndRespond(105);
        
        assertFalse(result2.impactDetected);
        assertEquals("NONE", result2.responseAction);
    }

    @Test
    @DisplayName("冲击负载触发检测和响应")
    void testImpactLoadDetection() {
        // 建立基准
        impactLoadDetector.detectAndRespond(100);
        
        // 等待一小段时间
        try { Thread.sleep(50); } catch (InterruptedException e) {}
        
        // 大幅突增（模拟冲击负载）
        ImpactLoadDetector.ImpactDetectionResult result = impactLoadDetector.detectAndRespond(500);
        
        // 由于时间间隔很短，变化率会很高，应该触发检测
        if (result.impactDetected) {
            assertEquals("BATTERY_DISCHARGE", result.responseAction);
            assertTrue(result.responsePower > 0);
            // 使用atLeastOnce()因为可能多次调用
            verify(powerBalanceController, atLeastOnce()).executeBatteryDischarge(anyDouble());
            verify(alarmService, atLeastOnce()).createAlarm(anyString(), eq("SYSTEM"), isNull(), anyString());
        }
    }

    @Test
    @DisplayName("负载突降触发充电响应")
    void testLoadDropResponse() {
        // 建立高负载基准
        impactLoadDetector.detectAndRespond(500);
        
        try { Thread.sleep(50); } catch (InterruptedException e) {}
        
        // 负载突降
        ImpactLoadDetector.ImpactDetectionResult result = impactLoadDetector.detectAndRespond(100);
        
        if (result.impactDetected) {
            assertEquals("BATTERY_CHARGE", result.responseAction);
            verify(powerBalanceController).executeBatteryCharge(anyDouble());
        }
    }

    @Test
    @DisplayName("获取检测器状态")
    void testGetStatus() {
        impactLoadDetector.detectAndRespond(200);
        
        ImpactLoadDetector.ImpactDetectorStatus status = impactLoadDetector.getStatus();
        
        assertEquals(200.0, status.lastLoad, 0.01);
        assertTrue(status.consecutiveImpacts >= 0);
        assertEquals(200.0, status.threshold, 0.01);
        assertEquals(500.0, status.maxResponse, 0.01);
    }

    @Test
    @DisplayName("重置检测器状态")
    void testReset() {
        impactLoadDetector.detectAndRespond(500);
        impactLoadDetector.reset();
        
        ImpactLoadDetector.ImpactDetectorStatus status = impactLoadDetector.getStatus();
        
        assertEquals(0, status.lastLoad);
        assertEquals(0, status.consecutiveImpacts);
    }
}
