package com.microgrid.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("光伏模拟模型单元测试")
class PvSimulationModelTest {

    private PvSimulationModel pvSimulationModel;

    @BeforeEach
    void setUp() {
        pvSimulationModel = new PvSimulationModel();
    }

    @Test
    @DisplayName("基本模拟功能测试")
    void testBasicSimulation() {
        PvSimulationModel.PvSimulationResult result = pvSimulationModel.simulate(
            500.0,  // 500kW容量
            1250,   // 1250块面板
            30.0,   // 30度倾角
            0.20,   // 20%效率
            25.0,   // 25度环境温度
            800.0   // 800W/m²辐照度
        );

        assertNotNull(result);
        assertTrue(result.power >= 0, "功率应为非负数");
        assertTrue(result.voltage > 0, "电压应为正数");
        assertTrue(result.current >= 0, "电流应为非负数");
        assertTrue(result.efficiency > 0 && result.efficiency <= 1, "效率应在0-1之间");
    }

    @Test
    @DisplayName("零辐照度测试")
    void testZeroIrradiance() {
        PvSimulationModel.PvSimulationResult result = pvSimulationModel.simulate(
            500.0, 1250, 30.0, 0.20, 25.0, 0.0
        );

        assertEquals(0, result.power, 0.01, "零辐照度时功率应为0");
        assertEquals(0, result.current, 0.01, "零辐照度时电流应为0");
    }

    @Test
    @DisplayName("高温影响测试")
    void testHighTemperatureEffect() {
        // 标准温度
        PvSimulationModel.PvSimulationResult normalResult = pvSimulationModel.simulate(
            500.0, 1250, 30.0, 0.20, 25.0, 1000.0
        );

        // 高温
        PvSimulationModel.PvSimulationResult highTempResult = pvSimulationModel.simulate(
            500.0, 1250, 30.0, 0.20, 45.0, 1000.0
        );

        // 高温时效率应该降低
        assertTrue(highTempResult.efficiency <= normalResult.efficiency,
            "高温时效率应降低");
    }

    @Test
    @DisplayName("辐照度与功率关系测试")
    void testIrradiancePowerRelation() {
        PvSimulationModel.PvSimulationResult lowIrradiance = pvSimulationModel.simulate(
            500.0, 1250, 30.0, 0.20, 25.0, 400.0
        );

        PvSimulationModel.PvSimulationResult highIrradiance = pvSimulationModel.simulate(
            500.0, 1250, 30.0, 0.20, 25.0, 800.0
        );

        assertTrue(highIrradiance.power > lowIrradiance.power,
            "高辐照度时功率应更高");
    }

    @Test
    @DisplayName("电池温度计算测试")
    void testCellTemperatureCalculation() {
        PvSimulationModel.PvSimulationResult result = pvSimulationModel.simulate(
            500.0, 1250, 30.0, 0.20, 25.0, 1000.0
        );

        // 电池温度应高于环境温度
        assertTrue(result.cellTemperature > result.ambientTemperature,
            "电池温度应高于环境温度");
        // NOCT模型：电池温度 = 环境温度 + (NOCT-20) * G/800
        // 典型NOCT约45度，所以在1000W/m²时，电池温度约为 25 + 25*1000/800 = 56度
        assertTrue(result.cellTemperature < 80, "电池温度应在合理范围内");
    }

    @Test
    @DisplayName("填充因子计算测试")
    void testFillFactorCalculation() {
        PvSimulationModel.PvSimulationResult result = pvSimulationModel.simulate(
            500.0, 1250, 30.0, 0.20, 25.0, 1000.0
        );

        // 填充因子通常在0.7-0.85之间
        assertTrue(result.fillFactor >= 0.5 && result.fillFactor <= 0.9,
            "填充因子应在合理范围内: " + result.fillFactor);
    }

    @Test
    @DisplayName("性能比计算测试")
    void testPerformanceRatioCalculation() {
        PvSimulationModel.PvSimulationResult result = pvSimulationModel.simulate(
            500.0, 1250, 30.0, 0.20, 25.0, 1000.0
        );

        // 性能比通常在0.7-0.9之间
        assertTrue(result.performanceRatio >= 0.5 && result.performanceRatio <= 1.0,
            "性能比应在合理范围内: " + result.performanceRatio);
    }

    @Test
    @DisplayName("自动环境参数计算测试")
    void testAutoEnvironmentCalculation() {
        // 不提供环境参数，让模型自动计算
        PvSimulationModel.PvSimulationResult result = pvSimulationModel.simulate(
            500.0, 1250, 30.0, 0.20, null, null
        );

        assertNotNull(result);
        assertTrue(result.irradiance >= 0, "自动计算的辐照度应为非负数");
        assertTrue(result.ambientTemperature >= -20 && result.ambientTemperature <= 50,
            "自动计算的环境温度应在合理范围内");
    }

    @Test
    @DisplayName("不同倾角效率测试")
    void testTiltAngleEffect() {
        PvSimulationModel.PvSimulationResult tilt0 = pvSimulationModel.simulate(
            500.0, 1250, 0.0, 0.20, 25.0, 1000.0
        );

        PvSimulationModel.PvSimulationResult tilt30 = pvSimulationModel.simulate(
            500.0, 1250, 30.0, 0.20, 25.0, 1000.0
        );

        PvSimulationModel.PvSimulationResult tilt90 = pvSimulationModel.simulate(
            500.0, 1250, 90.0, 0.20, 25.0, 1000.0
        );

        // 不同倾角应产生不同功率（取决于太阳位置）
        assertNotNull(tilt0);
        assertNotNull(tilt30);
        assertNotNull(tilt90);
    }

    @Test
    @DisplayName("容量与功率比例测试")
    void testCapacityPowerRatio() {
        PvSimulationModel.PvSimulationResult small = pvSimulationModel.simulate(
            100.0, 250, 30.0, 0.20, 25.0, 1000.0
        );

        PvSimulationModel.PvSimulationResult large = pvSimulationModel.simulate(
            500.0, 1250, 30.0, 0.20, 25.0, 1000.0
        );

        // 大容量系统功率应更高
        assertTrue(large.power > small.power, "大容量系统功率应更高");
        
        // 功率比例应接近容量比例
        double powerRatio = large.power / small.power;
        double capacityRatio = 500.0 / 100.0;
        assertTrue(Math.abs(powerRatio - capacityRatio) < capacityRatio * 0.2,
            "功率比例应接近容量比例");
    }
}
