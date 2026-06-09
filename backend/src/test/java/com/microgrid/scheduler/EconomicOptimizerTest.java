package com.microgrid.scheduler;

import com.microgrid.service.BatteryService;
import com.microgrid.service.GridExportService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("经济优化控制器测试")
class EconomicOptimizerTest {

    @Mock
    private BatteryService batteryService;

    @Mock
    private GridExportService gridExportService;

    @Mock
    private PowerBalanceController powerBalanceController;

    @InjectMocks
    private EconomicOptimizer economicOptimizer;

    @BeforeEach
    void setUp() {
        // 设置默认mock行为
        lenient().when(batteryService.getRealtimeData()).thenReturn(Collections.singletonList(
            Map.of("soc", BigDecimal.valueOf(50))
        ));
        lenient().when(gridExportService.processGridExchange(anyDouble(), anyDouble(), anyDouble()))
            .thenReturn(Map.of("action", "BALANCED", "power", 0.0));
    }

    @Test
    @DisplayName("谷时充电策略")
    void testValleyCharging() {
        when(gridExportService.getPricePeriod(anyInt())).thenReturn("VALLEY");
        when(gridExportService.getImportPrice("VALLEY")).thenReturn(0.4);
        when(batteryService.getRealtimeData()).thenReturn(Collections.singletonList(
            Map.of("soc", BigDecimal.valueOf(30)) // SOC较低
        ));

        economicOptimizer.executeEconomicOptimization(0, 100, 50);

        // 谷时SOC低应该充电
        verify(powerBalanceController, atLeastOnce()).executeBatteryCharge(anyDouble());
    }

    @Test
    @DisplayName("峰时放电策略")
    void testPeakDischarging() {
        when(gridExportService.getPricePeriod(anyInt())).thenReturn("PEAK");
        when(gridExportService.getImportPrice("PEAK")).thenReturn(1.2);
        when(batteryService.getRealtimeData()).thenReturn(Collections.singletonList(
            Map.of("soc", BigDecimal.valueOf(70)) // SOC较高
        ));

        economicOptimizer.executeEconomicOptimization(-100, 50, 50); // 功率不足

        // 峰时功率不足且SOC高应该放电（可能调用多次：峰谷套利+自发自用）
        verify(powerBalanceController, atLeastOnce()).executeBatteryDischarge(anyDouble());
    }

    @Test
    @DisplayName("高SOC不再充电")
    void testHighSocNoCharging() {
        when(gridExportService.getPricePeriod(anyInt())).thenReturn("VALLEY");
        when(batteryService.getRealtimeData()).thenReturn(Collections.singletonList(
            Map.of("soc", BigDecimal.valueOf(95)) // SOC已经很高，超过90%
        ));

        economicOptimizer.executeEconomicOptimization(0, 100, 50);

        // SOC高于90%不应该充电（峰谷套利阈值80%，自发自用阈值90%）
        verify(powerBalanceController, never()).executeBatteryCharge(anyDouble());
    }

    @Test
    @DisplayName("低SOC不再放电")
    void testLowSocNoDischarging() {
        when(gridExportService.getPricePeriod(anyInt())).thenReturn("PEAK");
        when(gridExportService.getImportPrice("PEAK")).thenReturn(1.2);
        when(batteryService.getRealtimeData()).thenReturn(Collections.singletonList(
            Map.of("soc", BigDecimal.valueOf(15)) // SOC很低，低于20%
        ));

        economicOptimizer.executeEconomicOptimization(-100, 50, 50);

        // SOC低于20%不应该放电（峰谷套利阈值30%，自发自用阈值20%）
        verify(powerBalanceController, never()).executeBatteryDischarge(anyDouble());
    }

    @Test
    @DisplayName("电网交换处理")
    void testGridExchangeProcessing() {
        when(gridExportService.getPricePeriod(anyInt())).thenReturn("NORMAL");
        when(gridExportService.processGridExchange(anyDouble(), anyDouble(), anyDouble()))
            .thenReturn(Map.of("action", "EXPORT", "power", 100.0));

        economicOptimizer.executeEconomicOptimization(100, 80, 20);

        verify(gridExportService).processGridExchange(eq(100.0), eq(80.0), eq(20.0));
    }

    @Test
    @DisplayName("计算预期节省成本")
    void testCalculateExpectedSavings() {
        when(gridExportService.getImportPrice("PEAK")).thenReturn(1.2);
        when(gridExportService.getImportPrice("VALLEY")).thenReturn(0.4);

        double savings = economicOptimizer.calculateExpectedSavings(100, 100);

        // 峰时放电100kWh节省120元，谷时充电100kWh花费40元，净节省80元
        assertEquals(80, savings, 0.01);
    }

    @Test
    @DisplayName("获取优化建议-谷时")
    void testGetOptimizationSuggestionsValley() {
        when(gridExportService.getPricePeriod(anyInt())).thenReturn("VALLEY");
        when(batteryService.getRealtimeData()).thenReturn(Collections.singletonList(
            Map.of("soc", BigDecimal.valueOf(40))
        ));

        Map<String, Object> suggestions = economicOptimizer.getOptimizationSuggestions();

        assertEquals("VALLEY", suggestions.get("period"));
        assertEquals("CHARGE", suggestions.get("recommendedAction"));
        assertTrue(((Double) suggestions.get("recommendedPower")) > 0);
    }

    @Test
    @DisplayName("获取优化建议-峰时")
    void testGetOptimizationSuggestionsPeak() {
        when(gridExportService.getPricePeriod(anyInt())).thenReturn("PEAK");
        when(batteryService.getRealtimeData()).thenReturn(Collections.singletonList(
            Map.of("soc", BigDecimal.valueOf(60))
        ));

        Map<String, Object> suggestions = economicOptimizer.getOptimizationSuggestions();

        assertEquals("PEAK", suggestions.get("period"));
        assertEquals("DISCHARGE", suggestions.get("recommendedAction"));
    }
}
