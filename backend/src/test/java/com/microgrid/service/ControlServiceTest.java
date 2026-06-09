package com.microgrid.service;

import com.microgrid.entity.BatterySystem;
import com.microgrid.mapper.ControlStrategyMapper;
import com.microgrid.mapper.PvDataMapper;
import com.microgrid.mapper.WindDataMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("控制服务单元测试")
class ControlServiceTest {

    @Mock
    private ControlStrategyMapper strategyMapper;

    @Mock
    private PvDataMapper pvDataMapper;

    @Mock
    private WindDataMapper windDataMapper;

    @Mock
    private BatteryService batteryService;

    @Mock
    private PvService pvService;

    @Mock
    private WindService windService;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private ControlService controlService;

    private BatterySystem mockBattery;

    @BeforeEach
    void setUp() {
        // 创建mock电池系统
        mockBattery = new BatterySystem();
        mockBattery.setId(1L);
        mockBattery.setCapacity(BigDecimal.valueOf(1000));
        mockBattery.setMaxChargeRate(BigDecimal.valueOf(250));
        mockBattery.setMaxDischargeRate(BigDecimal.valueOf(250));
        mockBattery.setSocMin(BigDecimal.valueOf(0.1));
        mockBattery.setSocMax(BigDecimal.valueOf(0.9));
        mockBattery.setChargeEfficiency(BigDecimal.valueOf(0.95));
        mockBattery.setDischargeEfficiency(BigDecimal.valueOf(0.95));

        // 设置默认mock行为
        lenient().when(batteryService.listSystems()).thenReturn(Collections.singletonList(mockBattery));
        lenient().when(batteryService.getAverageSoc()).thenReturn(0.5);
    }

    @Test
    @DisplayName("PID控制器正常工作")
    void testPidControl() {
        Map<String, Object> params = Map.of("kp", 0.5, "ki", 0.1, "kd", 0.05);
        
        // 测试正偏差
        Map<String, Object> result = controlService.pidControl(100, 80, params);
        
        assertNotNull(result);
        assertTrue(result.containsKey("output"));
        assertTrue(result.containsKey("error"));
        
        BigDecimal error = (BigDecimal) result.get("error");
        assertEquals(0, error.compareTo(BigDecimal.valueOf(20)));
    }

    @Test
    @DisplayName("PID控制器积分限幅")
    void testPidIntegralLimit() {
        Map<String, Object> params = Map.of("kp", 0.5, "ki", 1.0, "kd", 0.05);
        
        // 连续多次大偏差，测试积分限幅
        for (int i = 0; i < 100; i++) {
            controlService.pidControl(1000, 0, params);
        }
        
        Map<String, Object> result = controlService.pidControl(1000, 0, params);
        BigDecimal iTerm = (BigDecimal) result.get("iTerm");
        
        // 积分项应该被限制在1000以内
        assertTrue(iTerm.doubleValue() <= 1000);
    }

    @Test
    @DisplayName("MPC控制器基本功能")
    void testMpcControl() {
        double[] forecast = {100, 150, 200, 180, 120, 80, 50, 30};
        Map<String, Object> params = Map.of(
            "horizon", 8,
            "weights", Map.of("cost", 0.35, "stability", 0.35, "batteryLife", 0.15, "selfConsumption", 0.15)
        );
        
        Map<String, Object> result = controlService.mpcControl(forecast, params);
        
        assertNotNull(result);
        assertTrue(result.containsKey("optimalOutput"));
        assertTrue(result.containsKey("controlSequence"));
        assertTrue(result.containsKey("predictedSoc"));
        assertTrue(result.containsKey("predictedGridExchange"));
        assertTrue(result.containsKey("batteryCycling"));
        assertTrue(result.containsKey("selfConsumptionRate"));
        assertEquals("MPC-MultiObjective-Robust", result.get("algorithm"));
    }

    @Test
    @DisplayName("MPC多目标优化权重配置")
    void testMpcMultiObjectiveWeights() {
        double[] forecast = {100, 150, 200};
        
        // 测试经济性优先
        Map<String, Object> economicParams = Map.of(
            "horizon", 3,
            "weights", Map.of("cost", 0.7, "stability", 0.1, "batteryLife", 0.1, "selfConsumption", 0.1)
        );
        Map<String, Object> economicResult = controlService.mpcControl(forecast, economicParams);
        assertNotNull(economicResult.get("weights"));
        
        // 测试稳定性优先
        Map<String, Object> stabilityParams = Map.of(
            "horizon", 3,
            "weights", Map.of("cost", 0.1, "stability", 0.7, "batteryLife", 0.1, "selfConsumption", 0.1)
        );
        Map<String, Object> stabilityResult = controlService.mpcControl(forecast, stabilityParams);
        assertNotNull(stabilityResult.get("weights"));
    }

    @Test
    @DisplayName("MPC鲁棒性参数")
    void testMpcRobustness() {
        double[] forecast = {100, 150, 200};
        Map<String, Object> params = Map.of(
            "horizon", 3,
            "uncertaintyMargin", 0.2,
            "weights", Map.of("cost", 0.35, "stability", 0.35, "batteryLife", 0.15, "selfConsumption", 0.15)
        );
        
        Map<String, Object> result = controlService.mpcControl(forecast, params);
        assertNotNull(result);
        assertTrue(result.containsKey("optimalOutput"));
    }

    @Test
    @DisplayName("MPC控制器SOC约束")
    void testMpcSocConstraints() {
        // 大功率不平衡，测试SOC约束
        double[] forecast = new double[24];
        for (int i = 0; i < 24; i++) {
            forecast[i] = 500; // 持续大功率盈余
        }
        
        Map<String, Object> params = Map.of(
            "horizon", 24,
            "weights", Map.of("cost", 0.4, "stability", 0.6)
        );
        
        Map<String, Object> result = controlService.mpcControl(forecast, params);
        Object[] predictedSoc = (Object[]) result.get("predictedSoc");
        
        // 所有预测SOC应该在约束范围内
        for (Object soc : predictedSoc) {
            double socValue = ((BigDecimal) soc).doubleValue();
            assertTrue(socValue >= 10 && socValue <= 90, 
                "SOC should be within 10-90%, but was " + socValue);
        }
    }

    @Test
    @DisplayName("MPC控制器功率约束")
    void testMpcPowerConstraints() {
        double[] forecast = {1000}; // 超大功率不平衡
        Map<String, Object> params = Map.of("horizon", 1, "weights", Map.of("cost", 0.5, "stability", 0.5));
        
        Map<String, Object> result = controlService.mpcControl(forecast, params);
        BigDecimal optimalOutput = (BigDecimal) result.get("optimalOutput");
        
        // 输出应该被限制在最大功率范围内
        assertTrue(Math.abs(optimalOutput.doubleValue()) <= 500,
            "Output should be within ±500kW, but was " + optimalOutput);
    }

    @Test
    @DisplayName("确定控制动作")
    void testDetermineAction() {
        // 通过executeControl间接测试
        // 这里直接测试边界条件
        Map<String, Object> params = Map.of("kp", 1.0, "ki", 0.0, "kd", 0.0);
        
        // 大正偏差 -> 充电
        Map<String, Object> result1 = controlService.pidControl(100, 0, params);
        assertTrue(((BigDecimal) result1.get("output")).doubleValue() > 50);
        
        // 大负偏差 -> 放电
        Map<String, Object> result2 = controlService.pidControl(0, 100, params);
        assertTrue(((BigDecimal) result2.get("output")).doubleValue() < -50);
    }
}
