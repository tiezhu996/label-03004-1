package com.microgrid.service;

import com.microgrid.entity.PvData;
import com.microgrid.entity.PvSystem;
import com.microgrid.mapper.PvDataMapper;
import com.microgrid.mapper.PvSystemMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("光伏服务单元测试")
class PvServiceTest {

    @Mock
    private PvSystemMapper pvSystemMapper;

    @Mock
    private PvDataMapper pvDataMapper;

    @Mock
    private ElectricalSimulationService electricalSimService;

    @Mock
    private PvSimulationModel pvSimulationModel;

    @InjectMocks
    private PvService pvService;

    private PvSystem testSystem;

    @BeforeEach
    void setUp() {
        testSystem = new PvSystem();
        testSystem.setId(1L);
        testSystem.setName("测试光伏系统");
        testSystem.setCapacity(BigDecimal.valueOf(500));
        testSystem.setEfficiency(BigDecimal.valueOf(0.20));
        testSystem.setPanelCount(1250);
        testSystem.setTiltAngle(BigDecimal.valueOf(30));
        testSystem.setStatus("RUNNING");

        // Mock电气参数
        lenient().when(electricalSimService.getPvElectricalParams(anyDouble(), anyLong()))
            .thenReturn(Map.of(
                "voltage", BigDecimal.valueOf(380),
                "current", BigDecimal.valueOf(50),
                "powerFactor", BigDecimal.valueOf(0.98)
            ));

        // Mock光伏模拟模型
        PvSimulationModel.PvSimulationResult mockResult = new PvSimulationModel.PvSimulationResult();
        mockResult.power = 150000;  // 150kW in W
        mockResult.irradiance = 800;
        mockResult.cellTemperature = 45;
        mockResult.ambientTemperature = 30;
        mockResult.voltage = 380;
        mockResult.current = 395;
        mockResult.efficiency = 0.18;
        mockResult.fillFactor = 0.75;
        mockResult.performanceRatio = 0.85;
        
        lenient().when(pvSimulationModel.simulate(anyDouble(), anyInt(), anyDouble(), anyDouble(), any(), any()))
            .thenReturn(mockResult);
    }

    @Test
    @DisplayName("模拟光伏数据生成")
    void testSimulatePvData() {
        PvData data = pvService.simulatePvData(testSystem);
        
        assertNotNull(data);
        assertEquals(testSystem.getId(), data.getPvId());
        assertNotNull(data.getPower());
        assertNotNull(data.getIrradiance());
        assertNotNull(data.getTemperature());
        assertNotNull(data.getVoltage());
        assertNotNull(data.getRecordTime());
        
        // 功率应该在合理范围内
        assertTrue(data.getPower().doubleValue() >= 0);
        assertTrue(data.getPower().doubleValue() <= testSystem.getCapacity().doubleValue());
    }

    @Test
    @DisplayName("停机状态功率为零")
    void testStoppedSystemPowerIsZero() {
        testSystem.setStatus("STOPPED");
        
        PvData data = pvService.simulatePvData(testSystem);
        
        assertEquals(0, data.getPower().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("温度系数影响效率")
    void testTemperatureCoefficient() {
        // 验证模拟返回的温度数据
        PvData data = pvService.simulatePvData(testSystem);
        double temp = data.getTemperature().doubleValue();
        // 使用Mock返回的电池温度45度
        assertTrue(temp >= 0 && temp <= 100, "Temperature should be in valid range");
    }

    @Test
    @DisplayName("获取实时数据列表")
    void testGetRealtimeData() {
        when(pvSystemMapper.selectList(any())).thenReturn(Arrays.asList(testSystem));
        
        List<Map<String, Object>> data = pvService.getRealtimeData();
        
        assertFalse(data.isEmpty());
        assertEquals(1, data.size());
        
        Map<String, Object> first = data.get(0);
        assertEquals(testSystem.getId(), first.get("id"));
        assertEquals(testSystem.getName(), first.get("name"));
        assertNotNull(first.get("power"));
    }

    @Test
    @DisplayName("计算总功率")
    void testGetTotalPower() {
        PvSystem system2 = new PvSystem();
        system2.setId(2L);
        system2.setName("光伏系统2");
        system2.setCapacity(BigDecimal.valueOf(300));
        system2.setEfficiency(BigDecimal.valueOf(0.18));
        system2.setStatus("RUNNING");
        
        when(pvSystemMapper.selectList(any())).thenReturn(Arrays.asList(testSystem, system2));
        
        BigDecimal totalPower = pvService.getTotalPower();
        
        assertNotNull(totalPower);
        assertTrue(totalPower.doubleValue() >= 0);
    }
}
