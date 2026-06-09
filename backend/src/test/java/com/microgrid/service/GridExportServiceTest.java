package com.microgrid.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("电上网管理服务测试")
class GridExportServiceTest {

    @Mock
    private GridService gridService;

    @InjectMocks
    private GridExportService gridExportService;

    @BeforeEach
    void setUp() {
        gridExportService.resetStatistics();
    }

    @Test
    @DisplayName("获取电上网配置")
    void testGetExportConfig() {
        Map<String, Object> config = gridExportService.getExportConfig();

        assertNotNull(config);
        assertTrue(config.containsKey("exportEnabled"));
        assertTrue(config.containsKey("maxExportPower"));
        assertTrue(config.containsKey("minExportPower"));
        assertTrue(config.containsKey("importPrices"));
        assertTrue(config.containsKey("exportPrices"));
        assertTrue(config.containsKey("peakHours"));
        assertTrue(config.containsKey("valleyHours"));
    }

    @Test
    @DisplayName("更新电上网配置")
    void testUpdateExportConfig() {
        Map<String, Object> newConfig = Map.of(
            "exportEnabled", false,
            "maxExportPower", 500.0
        );

        gridExportService.updateExportConfig(newConfig);

        Map<String, Object> config = gridExportService.getExportConfig();
        assertEquals(false, config.get("exportEnabled"));
        assertEquals(500.0, config.get("maxExportPower"));
    }

    @Test
    @DisplayName("获取当前电价")
    void testGetCurrentPrices() {
        Map<String, Object> prices = gridExportService.getCurrentPrices();

        assertNotNull(prices);
        assertTrue(prices.containsKey("currentHour"));
        assertTrue(prices.containsKey("period"));
        assertTrue(prices.containsKey("periodName"));
        assertTrue(prices.containsKey("importPrice"));
        assertTrue(prices.containsKey("exportPricePv"));
        assertTrue(prices.containsKey("exportPriceWind"));
    }

    @Test
    @DisplayName("电价时段判断-峰时")
    void testGetPricePeriodPeak() {
        assertEquals("PEAK", gridExportService.getPricePeriod(10));
        assertEquals("PEAK", gridExportService.getPricePeriod(15));
    }

    @Test
    @DisplayName("电价时段判断-谷时")
    void testGetPricePeriodValley() {
        assertEquals("VALLEY", gridExportService.getPricePeriod(2));
        assertEquals("VALLEY", gridExportService.getPricePeriod(23));
    }

    @Test
    @DisplayName("电价时段判断-平时")
    void testGetPricePeriodNormal() {
        assertEquals("NORMAL", gridExportService.getPricePeriod(8));
        assertEquals("NORMAL", gridExportService.getPricePeriod(20));
    }

    @Test
    @DisplayName("计算实际上网功率-正常情况")
    void testCalculateActualExportPowerNormal() {
        double actual = gridExportService.calculateActualExportPower(500);
        assertEquals(500, actual);
    }

    @Test
    @DisplayName("计算实际上网功率-超过限制")
    void testCalculateActualExportPowerExceedsLimit() {
        double actual = gridExportService.calculateActualExportPower(1500);
        assertEquals(1000, actual); // 默认最大上网功率1000kW
    }

    @Test
    @DisplayName("计算实际上网功率-低于阈值")
    void testCalculateActualExportPowerBelowThreshold() {
        double actual = gridExportService.calculateActualExportPower(5);
        assertEquals(0, actual); // 低于最小阈值10kW
    }

    @Test
    @DisplayName("计算实际上网功率-禁用上网")
    void testCalculateActualExportPowerDisabled() {
        gridExportService.updateExportConfig(Map.of("exportEnabled", false));
        
        double actual = gridExportService.calculateActualExportPower(500);
        assertEquals(0, actual);
    }

    @Test
    @DisplayName("处理电网交换-上网")
    void testProcessGridExchangeExport() {
        Map<String, Object> result = gridExportService.processGridExchange(200, 150, 50);

        assertEquals("EXPORT", result.get("action"));
        assertTrue(((Double) result.get("power")) > 0);
        assertTrue(result.containsKey("revenue"));
    }

    @Test
    @DisplayName("处理电网交换-购电")
    void testProcessGridExchangeImport() {
        Map<String, Object> result = gridExportService.processGridExchange(-200, 50, 50);

        assertEquals("IMPORT", result.get("action"));
        assertTrue(((Double) result.get("power")) > 0);
        assertTrue(result.containsKey("cost"));
    }

    @Test
    @DisplayName("处理电网交换-平衡")
    void testProcessGridExchangeBalanced() {
        Map<String, Object> result = gridExportService.processGridExchange(0, 100, 100);

        assertEquals("BALANCED", result.get("action"));
    }

    @Test
    @DisplayName("获取收益统计")
    void testGetRevenueStatistics() {
        // 先产生一些交易
        gridExportService.processGridExchange(200, 150, 50);
        gridExportService.processGridExchange(-100, 50, 50);

        Map<String, Object> stats = gridExportService.getRevenueStatistics();

        assertNotNull(stats);
        assertTrue(stats.containsKey("totalExportEnergy"));
        assertTrue(stats.containsKey("totalImportEnergy"));
        assertTrue(stats.containsKey("totalExportRevenue"));
        assertTrue(stats.containsKey("totalImportCost"));
        assertTrue(stats.containsKey("netRevenue"));
    }

    @Test
    @DisplayName("获取最近交易记录")
    void testGetRecentTransactions() {
        gridExportService.processGridExchange(200, 150, 50);
        gridExportService.processGridExchange(-100, 50, 50);

        List<Map<String, Object>> transactions = gridExportService.getRecentTransactions(10);

        assertNotNull(transactions);
        assertEquals(2, transactions.size());
    }

    @Test
    @DisplayName("获取24小时电价曲线")
    void testGetPriceCurve() {
        List<Map<String, Object>> curve = gridExportService.getPriceCurve();

        assertNotNull(curve);
        assertEquals(24, curve.size());
        
        for (Map<String, Object> point : curve) {
            assertTrue(point.containsKey("hour"));
            assertTrue(point.containsKey("period"));
            assertTrue(point.containsKey("importPrice"));
        }
    }

    @Test
    @DisplayName("重置统计数据")
    void testResetStatistics() {
        gridExportService.processGridExchange(200, 150, 50);
        gridExportService.resetStatistics();

        Map<String, Object> stats = gridExportService.getRevenueStatistics();
        assertEquals(0, ((java.math.BigDecimal) stats.get("totalExportEnergy")).doubleValue(), 0.01);
        assertEquals(0, ((java.math.BigDecimal) stats.get("totalImportEnergy")).doubleValue(), 0.01);
    }

    @Test
    @DisplayName("获取导入电价")
    void testGetImportPrice() {
        assertEquals(1.2, gridExportService.getImportPrice("PEAK"));
        assertEquals(0.8, gridExportService.getImportPrice("NORMAL"));
        assertEquals(0.4, gridExportService.getImportPrice("VALLEY"));
    }

    @Test
    @DisplayName("获取导出电价")
    void testGetExportPrice() {
        assertEquals(0.35, gridExportService.getExportPrice("PV"));
        assertEquals(0.38, gridExportService.getExportPrice("WIND"));
        assertEquals(0.50, gridExportService.getExportPrice("STORAGE"));
    }
}
