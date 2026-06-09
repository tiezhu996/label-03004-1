package com.microgrid.scheduler;

import com.microgrid.config.ControlParametersConfig;
import com.microgrid.service.AlarmService;
import com.microgrid.service.GridService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("稳定性控制器测试")
class StabilityControllerTest {

    @Mock
    private GridService gridService;

    @Mock
    private AlarmService alarmService;

    @Mock
    private PowerBalanceController powerBalanceController;

    @Mock
    private ControlParametersConfig config;

    @InjectMocks
    private StabilityController stabilityController;

    @BeforeEach
    void setUp() {
        // 设置默认配置参数
        ControlParametersConfig.StabilityParams stabilityParams = new ControlParametersConfig.StabilityParams();
        lenient().when(config.getStability()).thenReturn(stabilityParams);
    }

    private Map<String, Object> createGridStatus(String mode, double voltage, double frequency, double phaseAngle) {
        Map<String, Object> status = new HashMap<>();
        status.put("mode", mode);
        status.put("voltage", BigDecimal.valueOf(voltage));
        status.put("frequency", BigDecimal.valueOf(frequency));
        status.put("phaseAngle", BigDecimal.valueOf(phaseAngle));
        status.put("phaseAngleStable", Math.abs(phaseAngle) <= 20);
        return status;
    }

    @Test
    @DisplayName("并网模式不执行稳定性控制")
    void testGridConnectedModeNoControl() {
        Map<String, Object> gridStatus = createGridStatus("GRID_CONNECTED", 380, 50, 0);

        stabilityController.stabilizeSystem(gridStatus, 0);

        // 并网模式下不应该执行任何控制
        verifyNoInteractions(powerBalanceController);
    }

    @Test
    @DisplayName("孤岛模式正常状态")
    void testIslandedModeNormalState() {
        Map<String, Object> gridStatus = createGridStatus("ISLANDED", 380, 50, 0);
        when(gridService.droopControl(anyDouble(), anyDouble())).thenReturn(0.0);
        when(gridService.voltageQDroopControl(anyDouble(), anyDouble())).thenReturn(0.0);

        stabilityController.stabilizeSystem(gridStatus, 0);

        // 正常状态下不需要紧急控制
        verify(alarmService, never()).createAlarm(eq("ERROR"), anyString(), any(), anyString());
    }

    @Test
    @DisplayName("频率偏低触发放电")
    void testLowFrequencyTriggerDischarge() {
        Map<String, Object> gridStatus = createGridStatus("ISLANDED", 380, 49.5, 0);
        when(gridService.droopControl(anyDouble(), anyDouble())).thenReturn(250.0);
        when(gridService.voltageQDroopControl(anyDouble(), anyDouble())).thenReturn(0.0);

        stabilityController.stabilizeSystem(gridStatus, -100);

        // 频率偏低应该触发放电
        verify(powerBalanceController).executeBatteryDischarge(anyDouble());
    }

    @Test
    @DisplayName("频率偏高触发充电")
    void testHighFrequencyTriggerCharge() {
        Map<String, Object> gridStatus = createGridStatus("ISLANDED", 380, 50.5, 0);
        when(gridService.droopControl(anyDouble(), anyDouble())).thenReturn(-250.0);
        when(gridService.voltageQDroopControl(anyDouble(), anyDouble())).thenReturn(0.0);

        stabilityController.stabilizeSystem(gridStatus, 100);

        // 频率偏高应该触发充电
        verify(powerBalanceController).executeBatteryCharge(anyDouble());
    }

    @Test
    @DisplayName("电压偏低触发放电")
    void testLowVoltageTriggerDischarge() {
        Map<String, Object> gridStatus = createGridStatus("ISLANDED", 350, 50, 0);
        when(gridService.droopControl(anyDouble(), anyDouble())).thenReturn(0.0);
        when(gridService.voltageQDroopControl(anyDouble(), anyDouble())).thenReturn(200.0);

        stabilityController.stabilizeSystem(gridStatus, -100);

        // 电压偏低应该触发放电
        verify(powerBalanceController).executeBatteryDischarge(anyDouble());
    }

    @Test
    @DisplayName("相角不稳定触发紧急控制")
    void testPhaseAngleUnstableTriggerEmergency() {
        // 正相角时，emergencyPower = -200，会调用放电
        Map<String, Object> gridStatus = createGridStatus("ISLANDED", 380, 50, 25);
        gridStatus.put("phaseAngleStable", false);
        when(gridService.droopControl(anyDouble(), anyDouble())).thenReturn(0.0);
        when(gridService.voltageQDroopControl(anyDouble(), anyDouble())).thenReturn(0.0);

        stabilityController.stabilizeSystem(gridStatus, 0);

        // 正相角时触发放电（emergencyPower = phaseAngle > 0 ? -200 : 200）
        verify(powerBalanceController, atLeastOnce()).executeBatteryDischarge(anyDouble());
        verify(alarmService).createAlarm(eq("WARNING"), eq("SYSTEM"), isNull(), contains("相角偏差过大"));
    }

    @Test
    @DisplayName("严重相角偏差触发错误告警")
    void testSeverePhaseAngleTriggerError() {
        Map<String, Object> gridStatus = createGridStatus("ISLANDED", 380, 50, 35);
        gridStatus.put("phaseAngleStable", false);
        when(gridService.droopControl(anyDouble(), anyDouble())).thenReturn(0.0);
        when(gridService.voltageQDroopControl(anyDouble(), anyDouble())).thenReturn(0.0);

        stabilityController.stabilizeSystem(gridStatus, 0);

        // 严重相角偏差应该触发ERROR级别告警
        verify(alarmService).createAlarm(eq("ERROR"), eq("SYSTEM"), isNull(), contains("相角偏差超限"));
    }

    @Test
    @DisplayName("获取无功补偿量")
    void testGetReactiveCompensation() {
        double compensation = stabilityController.getReactiveCompensation();
        assertEquals(0, compensation); // 初始值为0
    }

    @Test
    @DisplayName("获取二次调频积分值")
    void testGetFrequencyIntegral() {
        double integral = stabilityController.getFrequencyIntegral();
        assertEquals(0, integral); // 初始值为0
    }

    @Test
    @DisplayName("下垂控制调用")
    void testDroopControlCalled() {
        Map<String, Object> gridStatus = createGridStatus("ISLANDED", 380, 49.9, 0);
        when(gridService.droopControl(anyDouble(), anyDouble())).thenReturn(50.0);
        when(gridService.voltageQDroopControl(anyDouble(), anyDouble())).thenReturn(0.0);

        stabilityController.stabilizeSystem(gridStatus, 0);

        // 验证下垂控制被调用
        verify(gridService).droopControl(anyDouble(), eq(500.0)); // 频率下垂系数
        verify(gridService).voltageQDroopControl(anyDouble(), eq(200.0)); // 电压下垂系数
    }
}
