package com.microgrid.scheduler;

import com.microgrid.service.BatteryService;
import com.microgrid.service.GridExportService;
import com.microgrid.service.LoadService;
import com.microgrid.service.PvService;
import com.microgrid.service.WindService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("MPC控制器单元测试")
class MPCControllerTest {

    @Mock
    private PvService pvService;

    @Mock
    private WindService windService;

    @Mock
    private BatteryService batteryService;

    @Mock
    private LoadService loadService;

    @Mock
    private GridExportService gridExportService;

    @Mock
    private PowerBalanceController powerBalanceController;

    @InjectMocks
    private MPCController mpcController;

    @BeforeEach
    void setUp() {
        // Mock PV功率
        lenient().when(pvService.getTotalPower()).thenReturn(BigDecimal.valueOf(200));

        // Mock风电功率
        lenient().when(windService.getTotalPower()).thenReturn(BigDecimal.valueOf(100));

        // Mock负载功率
        lenient().when(loadService.getTotalPower()).thenReturn(BigDecimal.valueOf(250));

        // Mock电池数据
        Map<String, Object> batteryData = new HashMap<>();
        batteryData.put("id", 1L);
        batteryData.put("name", "测试电池");
        batteryData.put("soc", BigDecimal.valueOf(50));
        batteryData.put("capacity", BigDecimal.valueOf(500));
        batteryData.put("maxChargePower", BigDecimal.valueOf(100));
        batteryData.put("maxDischargePower", BigDecimal.valueOf(100));
        batteryData.put("mode", "STANDBY");
        lenient().when(batteryService.getRealtimeData()).thenReturn(Arrays.asList(batteryData));
    }

    @Test
    @DisplayName("MPC优化执行测试")
    void testExecuteMPCOptimization() {
        MPCController.MPCResult result = mpcController.executeMPCOptimization();

        assertNotNull(result);
        assertNotNull(result.optimalControlSequence);
        assertNotNull(result.predictedStates);
        assertNotNull(result.action);
    }

    @Test
    @DisplayName("预测成本计算测试")
    void testCostCalculation() {
        MPCController.MPCResult result = mpcController.executeMPCOptimization();

        assertTrue(result.totalCost >= 0, "预测成本应为非负数");
    }

    @Test
    @DisplayName("控制序列长度测试")
    void testControlSequenceLength() {
        MPCController.MPCResult result = mpcController.executeMPCOptimization();

        assertEquals(12, result.optimalControlSequence.length, "控制序列长度应等于控制时域");
    }

    @Test
    @DisplayName("预测状态矩阵维度测试")
    void testPredictedStatesDimension() {
        MPCController.MPCResult result = mpcController.executeMPCOptimization();

        assertEquals(24, result.predictedStates.length, "预测状态行数应等于预测时域");
        assertEquals(3, result.predictedStates[0].length, "预测状态列数应为3（SOC, gridPower, loadPower）");
    }

    @Test
    @DisplayName("最优电池功率范围测试")
    void testOptimalBatteryPowerRange() {
        MPCController.MPCResult result = mpcController.executeMPCOptimization();

        // 电池功率应在合理范围内（基于容量500kWh，0.25C倍率，最大125kW）
        assertTrue(Math.abs(result.optimalBatteryPower) <= 200, 
            "电池功率应在合理范围内: " + result.optimalBatteryPower);
    }

    @Test
    @DisplayName("SOC预测约束测试")
    void testSOCPredictionConstraints() {
        MPCController.MPCResult result = mpcController.executeMPCOptimization();

        // 验证预测的SOC在约束范围内
        for (int i = 0; i < result.predictedStates.length; i++) {
            double predictedSoc = result.predictedStates[i][0];
            assertTrue(predictedSoc >= 0 && predictedSoc <= 1, 
                "预测SOC应在0-1范围内: " + predictedSoc + " at step " + i);
        }
    }

    @Test
    @DisplayName("动作描述生成测试")
    void testActionDescription() {
        MPCController.MPCResult result = mpcController.executeMPCOptimization();

        assertNotNull(result.action);
        assertFalse(result.action.isEmpty(), "动作描述不应为空");
    }
}
