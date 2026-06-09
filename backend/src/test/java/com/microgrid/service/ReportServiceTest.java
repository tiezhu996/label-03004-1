package com.microgrid.service;

import com.microgrid.entity.GridStatus;
import com.microgrid.entity.LoadData;
import com.microgrid.entity.PvData;
import com.microgrid.entity.WindData;
import com.microgrid.mapper.BatteryDataMapper;
import com.microgrid.mapper.DispatchRecordMapper;
import com.microgrid.mapper.GridStatusMapper;
import com.microgrid.mapper.LoadDataMapper;
import com.microgrid.mapper.PvDataMapper;
import com.microgrid.mapper.WindDataMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 月报对比分析回归测试
 * 覆盖发电量、用电量、净收益三行指标的环比/同比与各期绝对值字段。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("月报对比分析单元测试")
class ReportServiceTest {

    @Mock
    private PvDataMapper pvDataMapper;
    @Mock
    private WindDataMapper windDataMapper;
    @Mock
    private BatteryDataMapper batteryDataMapper;
    @Mock
    private LoadDataMapper loadDataMapper;
    @Mock
    private GridStatusMapper gridStatusMapper;
    @Mock
    private DispatchRecordMapper dispatchRecordMapper;

    @InjectMocks
    private ReportService reportService;

    /**
     * 构造一条 PvData / WindData / LoadData / GridStatus
     * 选取功率为整 60 的倍数，使得 kWh = power / 60 为整数，便于断言。
     */
    private PvData pv(double power) {
        PvData d = new PvData();
        d.setPower(BigDecimal.valueOf(power));
        d.setRecordTime(LocalDateTime.of(2025, 1, 15, 12, 0));
        return d;
    }

    private WindData wind(double power) {
        WindData d = new WindData();
        d.setPower(BigDecimal.valueOf(power));
        d.setRecordTime(LocalDateTime.of(2025, 1, 15, 12, 0));
        return d;
    }

    private LoadData load(double power) {
        LoadData d = new LoadData();
        d.setPower(BigDecimal.valueOf(power));
        d.setRecordTime(LocalDateTime.of(2025, 1, 15, 12, 0));
        return d;
    }

    private GridStatus grid(double gridPower) {
        GridStatus g = new GridStatus();
        g.setGridPower(BigDecimal.valueOf(gridPower));
        g.setVoltage(BigDecimal.valueOf(380));
        g.setFrequency(BigDecimal.valueOf(50));
        // hour=12 -> NORMAL_PRICE = 0.8
        g.setRecordTime(LocalDateTime.of(2025, 1, 15, 12, 0));
        return g;
    }

    /**
     * 通过反射调用私有方法 calculateComparison，避免依赖 generateMonthlyReport 中
     * 的 dailyTrend 等其它分支导致 mock 序列过于复杂。
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> invokeCalculateComparison(int year, int month) throws Exception {
        Method m = ReportService.class.getDeclaredMethod("calculateComparison", int.class, int.class);
        m.setAccessible(true);
        return (Map<String, Object>) m.invoke(reportService, year, month);
    }

    @Test
    @DisplayName("发电量/用电量/净收益三行指标的环比同比均能正确计算")
    void testMonthlyReportComparisonAllThreeMetrics() throws Exception {
        // ============ 当月数据 ============
        // pv 100kWh + wind 100kWh = 总发电 200kWh
        // load 200kWh
        // grid 净交互为 0：importCost=0, exportRevenue=0
        // selfConsumeSaving = min(200,200) * 0.8 = 160 -> totalBenefit = 160
        List<PvData> currentPv = Arrays.asList(pv(6000));
        List<WindData> currentWind = Arrays.asList(wind(6000));
        List<LoadData> currentLoad = Arrays.asList(load(12000));
        List<GridStatus> currentGrid = Arrays.asList(grid(0));

        // ============ 上月数据 ============
        // pv 50 + wind 50 = 100, load 100, ben = min(100,100)*0.8 = 80
        List<PvData> lastMonthPv = Arrays.asList(pv(3000));
        List<WindData> lastMonthWind = Arrays.asList(wind(3000));
        List<LoadData> lastMonthLoad = Arrays.asList(load(6000));
        List<GridStatus> lastMonthGrid = Arrays.asList(grid(0));

        // ============ 去年同期数据 ============
        // pv 20 + wind 20 = 40, load 50, ben = min(40,50)*0.8 = 32
        List<PvData> lastYearPv = Arrays.asList(pv(1200));
        List<WindData> lastYearWind = Arrays.asList(wind(1200));
        List<LoadData> lastYearLoad = Arrays.asList(load(3000));
        List<GridStatus> lastYearGrid = Arrays.asList(grid(0));

        // calculateComparison 内 calculatePeriodMetrics 调用顺序：
        //   pv -> wind -> load -> grid(calculateGridStats) -> grid(calculateEconomicAnalysis)
        // 三期共依次调用 当月/上月/去年。
        when(pvDataMapper.selectList(any())).thenReturn(currentPv, lastMonthPv, lastYearPv);
        when(windDataMapper.selectList(any())).thenReturn(currentWind, lastMonthWind, lastYearWind);
        when(loadDataMapper.selectList(any())).thenReturn(currentLoad, lastMonthLoad, lastYearLoad);
        when(gridStatusMapper.selectList(any())).thenReturn(
            currentGrid, currentGrid,
            lastMonthGrid, lastMonthGrid,
            lastYearGrid, lastYearGrid
        );

        Map<String, Object> comparison = invokeCalculateComparison(2025, 1);

        assertNotNull(comparison);

        // ---------- 各期绝对值 ----------
        assertEquals(200.0, ((Number) comparison.get("currentGeneration")).doubleValue(), 0.01);
        assertEquals(100.0, ((Number) comparison.get("lastMonthGeneration")).doubleValue(), 0.01);
        assertEquals(40.0, ((Number) comparison.get("lastYearGeneration")).doubleValue(), 0.01);

        assertEquals(200.0, ((Number) comparison.get("currentConsumption")).doubleValue(), 0.01);
        assertEquals(100.0, ((Number) comparison.get("lastMonthConsumption")).doubleValue(), 0.01);
        assertEquals(50.0, ((Number) comparison.get("lastYearConsumption")).doubleValue(), 0.01);

        assertEquals(160.0, ((Number) comparison.get("currentProfit")).doubleValue(), 0.01);
        assertEquals(80.0, ((Number) comparison.get("lastMonthProfit")).doubleValue(), 0.01);
        assertEquals(32.0, ((Number) comparison.get("lastYearProfit")).doubleValue(), 0.01);

        // ---------- 环比 (相对上月) ----------
        // 发电: (200-100)/100*100 = 100
        // 用电: (200-100)/100*100 = 100
        // 净收益: (160-80)/80*100 = 100
        assertEquals(100.0, ((Number) comparison.get("generationMoM")).doubleValue(), 0.01);
        assertEquals(100.0, ((Number) comparison.get("consumptionMoM")).doubleValue(), 0.01);
        assertEquals(100.0, ((Number) comparison.get("profitMoM")).doubleValue(), 0.01);

        // ---------- 同比 (相对去年同期) ----------
        // 发电: (200-40)/40*100 = 400
        // 用电: (200-50)/50*100 = 300
        // 净收益: (160-32)/32*100 = 400
        assertEquals(400.0, ((Number) comparison.get("generationYoY")).doubleValue(), 0.01);
        assertEquals(300.0, ((Number) comparison.get("consumptionYoY")).doubleValue(), 0.01);
        assertEquals(400.0, ((Number) comparison.get("profitYoY")).doubleValue(), 0.01);
    }

    @Test
    @DisplayName("基期数据缺失时环比同比为 0，但当期绝对值仍能正确返回")
    void testMonthlyReportComparisonWithEmptyBasePeriod() throws Exception {
        // 当月有数据：pv 100 + wind 0 = 100，load 50，grid 净交互为 0
        // ben = min(100,50)*0.8 = 40
        List<PvData> currentPv = Arrays.asList(pv(6000));
        List<WindData> currentWind = Collections.emptyList();
        List<LoadData> currentLoad = Arrays.asList(load(3000));
        List<GridStatus> currentGrid = Arrays.asList(grid(0));

        // 上月与去年同期均无数据
        List<PvData> emptyPv = Collections.emptyList();
        List<WindData> emptyWind = Collections.emptyList();
        List<LoadData> emptyLoad = Collections.emptyList();
        List<GridStatus> emptyGrid = Collections.emptyList();

        when(pvDataMapper.selectList(any())).thenReturn(currentPv, emptyPv, emptyPv);
        when(windDataMapper.selectList(any())).thenReturn(currentWind, emptyWind, emptyWind);
        when(loadDataMapper.selectList(any())).thenReturn(currentLoad, emptyLoad, emptyLoad);
        when(gridStatusMapper.selectList(any())).thenReturn(
            currentGrid, currentGrid,
            emptyGrid, emptyGrid,
            emptyGrid, emptyGrid
        );

        Map<String, Object> comparison = invokeCalculateComparison(2025, 1);

        // 当月绝对值
        assertEquals(100.0, ((Number) comparison.get("currentGeneration")).doubleValue(), 0.01);
        assertEquals(50.0, ((Number) comparison.get("currentConsumption")).doubleValue(), 0.01);
        assertEquals(40.0, ((Number) comparison.get("currentProfit")).doubleValue(), 0.01);

        // 基期绝对值为 0
        assertEquals(0.0, ((Number) comparison.get("lastMonthGeneration")).doubleValue(), 0.01);
        assertEquals(0.0, ((Number) comparison.get("lastYearGeneration")).doubleValue(), 0.01);

        // 基期为 0 时变化率返回 0（避免除零异常）
        assertEquals(0.0, ((Number) comparison.get("generationMoM")).doubleValue(), 0.01);
        assertEquals(0.0, ((Number) comparison.get("consumptionMoM")).doubleValue(), 0.01);
        assertEquals(0.0, ((Number) comparison.get("profitMoM")).doubleValue(), 0.01);
        assertEquals(0.0, ((Number) comparison.get("generationYoY")).doubleValue(), 0.01);
        assertEquals(0.0, ((Number) comparison.get("consumptionYoY")).doubleValue(), 0.01);
        assertEquals(0.0, ((Number) comparison.get("profitYoY")).doubleValue(), 0.01);
    }

    @Test
    @DisplayName("comparison 结果包含前端所需的全部 15 个字段")
    void testComparisonContainsAllFrontendFields() throws Exception {
        when(pvDataMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(windDataMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(loadDataMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(gridStatusMapper.selectList(any())).thenReturn(Collections.emptyList());

        Map<String, Object> comparison = invokeCalculateComparison(2025, 1);

        // 前端 Report.vue comparisonData 计算属性所需字段
        String[] requiredKeys = {
            "currentGeneration", "lastMonthGeneration", "lastYearGeneration",
            "generationMoM", "generationYoY",
            "currentConsumption", "lastMonthConsumption", "lastYearConsumption",
            "consumptionMoM", "consumptionYoY",
            "currentProfit", "lastMonthProfit", "lastYearProfit",
            "profitMoM", "profitYoY"
        };
        for (String key : requiredKeys) {
            assertTrue(comparison.containsKey(key), "comparison 缺少前端所需字段: " + key);
        }
    }
}
