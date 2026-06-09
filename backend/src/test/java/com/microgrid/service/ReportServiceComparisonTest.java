package com.microgrid.service;

import com.microgrid.entity.GridStatus;
import com.microgrid.entity.LoadData;
import com.microgrid.entity.PvData;
import com.microgrid.entity.WindData;
import com.microgrid.mapper.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
@DisplayName("月报对比分析回归测试")
class ReportServiceComparisonTest {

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

    private static final int TEST_YEAR = 2025;
    private static final int TEST_MONTH = 6;

    @BeforeEach
    void setUp() {
        AtomicInteger pvCallCount = new AtomicInteger(0);
        AtomicInteger windCallCount = new AtomicInteger(0);
        AtomicInteger loadCallCount = new AtomicInteger(0);
        AtomicInteger gridCallCount = new AtomicInteger(0);

        List<PvData> currentPv = buildPvData(6000, LocalDateTime.of(2025, 6, 15, 10, 0));
        List<PvData> lastMonthPv = buildPvData(3000, LocalDateTime.of(2025, 5, 15, 10, 0));
        List<PvData> lastYearPv = buildPvData(4800, LocalDateTime.of(2024, 6, 15, 10, 0));

        List<LoadData> currentLoad = buildLoadData(4800, LocalDateTime.of(2025, 6, 15, 10, 0));
        List<LoadData> lastMonthLoad = buildLoadData(4800, LocalDateTime.of(2025, 5, 15, 10, 0));
        List<LoadData> lastYearLoad = buildLoadData(2400, LocalDateTime.of(2024, 6, 15, 10, 0));

        List<GridStatus> currentGrid = buildGridData(0, LocalDateTime.of(2025, 6, 15, 10, 0));
        List<GridStatus> lastMonthGrid = buildGridData(0, LocalDateTime.of(2025, 5, 15, 10, 0));
        List<GridStatus> lastYearGrid = buildGridData(0, LocalDateTime.of(2024, 6, 15, 10, 0));

        lenient().when(pvDataMapper.selectList(any())).thenAnswer(invocation -> {
            int call = pvCallCount.getAndIncrement();
            if (call == 0 || call == 1) return currentPv;
            if (call == 2) return lastMonthPv;
            if (call == 3) return lastYearPv;
            return Collections.emptyList();
        });

        lenient().when(windDataMapper.selectList(any())).thenAnswer(invocation -> {
            int call = windCallCount.getAndIncrement();
            return Collections.emptyList();
        });

        lenient().when(loadDataMapper.selectList(any())).thenAnswer(invocation -> {
            int call = loadCallCount.getAndIncrement();
            if (call == 0 || call == 1) return currentLoad;
            if (call == 2) return lastMonthLoad;
            if (call == 3) return lastYearLoad;
            return Collections.emptyList();
        });

        lenient().when(gridStatusMapper.selectList(any())).thenAnswer(invocation -> {
            int call = gridCallCount.getAndIncrement();
            if (call <= 3) return currentGrid;
            if (call <= 5) return lastMonthGrid;
            if (call <= 7) return lastYearGrid;
            return Collections.emptyList();
        });

        lenient().when(batteryDataMapper.selectList(any())).thenReturn(Collections.emptyList());
        lenient().when(dispatchRecordMapper.selectList(any())).thenReturn(Collections.emptyList());
    }

    @Test
    @DisplayName("发电量对比分析应包含本期/上月/去年同期绝对值和环比同比")
    void testGenerationComparisonFields() {
        Map<String, Object> report = reportService.generateMonthlyReport(TEST_YEAR, TEST_MONTH);
        Map<String, Object> comparison = (Map<String, Object>) report.get("comparison");
        assertNotNull(comparison, "comparison对象不应为空");

        assertEquals(100.0, comparison.get("currentGeneration"), "本期发电量应为100kWh");
        assertEquals(50.0, comparison.get("lastMonthGeneration"), "上月发电量应为50kWh");
        assertEquals(80.0, comparison.get("lastYearGeneration"), "去年同期发电量应为80kWh");

        assertEquals(100.0, comparison.get("generationMoM"), "发电量环比应为(100-50)/50*100=100%");
        assertEquals(25.0, comparison.get("generationYoY"), "发电量同比应为(100-80)/80*100=25%");
    }

    @Test
    @DisplayName("用电量对比分析应包含本期/上月/去年同期绝对值和环比同比")
    void testConsumptionComparisonFields() {
        Map<String, Object> report = reportService.generateMonthlyReport(TEST_YEAR, TEST_MONTH);
        Map<String, Object> comparison = (Map<String, Object>) report.get("comparison");
        assertNotNull(comparison, "comparison对象不应为空");

        assertEquals(80.0, comparison.get("currentConsumption"), "本期用电量应为80kWh");
        assertEquals(80.0, comparison.get("lastMonthConsumption"), "上月用电量应为80kWh");
        assertEquals(40.0, comparison.get("lastYearConsumption"), "去年同期用电量应为40kWh");

        assertEquals(0.0, comparison.get("consumptionMoM"), "用电量环比应为(80-80)/80*100=0%");
        assertEquals(100.0, comparison.get("consumptionYoY"), "用电量同比应为(80-40)/40*100=100%");
    }

    @Test
    @DisplayName("净收益对比分析应包含本期/上月/去年同期绝对值和环比同比")
    void testProfitComparisonFields() {
        Map<String, Object> report = reportService.generateMonthlyReport(TEST_YEAR, TEST_MONTH);
        Map<String, Object> comparison = (Map<String, Object>) report.get("comparison");
        assertNotNull(comparison, "comparison对象不应为空");

        double currentProfit = (double) comparison.get("currentProfit");
        double lastMonthProfit = (double) comparison.get("lastMonthProfit");
        double lastYearProfit = (double) comparison.get("lastYearProfit");

        assertTrue(currentProfit > 0, "本期净收益应大于0");
        assertTrue(lastMonthProfit > 0, "上月净收益应大于0");
        assertTrue(lastYearProfit > 0, "去年同期净收益应大于0");

        assertNotNull(comparison.get("profitMoM"), "净收益环比不应为空");
        assertNotNull(comparison.get("profitYoY"), "净收益同比不应为空");
    }

    @Test
    @DisplayName("三行指标均非空：环比同比字段都有正确数值")
    void testAllThreeMetricsPresent() {
        Map<String, Object> report = reportService.generateMonthlyReport(TEST_YEAR, TEST_MONTH);
        Map<String, Object> comparison = (Map<String, Object>) report.get("comparison");
        assertNotNull(comparison, "comparison对象不应为空");

        String[] requiredKeys = {
            "currentGeneration", "lastMonthGeneration", "lastYearGeneration",
            "generationMoM", "generationYoY",
            "currentConsumption", "lastMonthConsumption", "lastYearConsumption",
            "consumptionMoM", "consumptionYoY",
            "currentProfit", "lastMonthProfit", "lastYearProfit",
            "profitMoM", "profitYoY"
        };

        for (String key : requiredKeys) {
            assertNotNull(comparison.get(key), "字段 '" + key + "' 不应为null");
        }
    }

    @Test
    @DisplayName("构造当月、上月、去年同期数据验证环比同比计算正确性")
    void testMoMAndYoYCalculationWithKnownData() {
        Map<String, Object> report = reportService.generateMonthlyReport(TEST_YEAR, TEST_MONTH);
        Map<String, Object> comparison = (Map<String, Object>) report.get("comparison");

        double currentGen = (double) comparison.get("currentGeneration");
        double lastMonthGen = (double) comparison.get("lastMonthGeneration");
        double lastYearGen = (double) comparison.get("lastYearGeneration");

        double expectedGenMoM = round((currentGen - lastMonthGen) / lastMonthGen * 100);
        double expectedGenYoY = round((currentGen - lastYearGen) / lastYearGen * 100);

        assertEquals(expectedGenMoM, comparison.get("generationMoM"),
            "发电量环比应等于(current-lastMonth)/lastMonth*100");
        assertEquals(expectedGenYoY, comparison.get("generationYoY"),
            "发电量同比应等于(current-lastYear)/lastYear*100");

        double currentLoad = (double) comparison.get("currentConsumption");
        double lastMonthLoad = (double) comparison.get("lastMonthConsumption");
        double lastYearLoad = (double) comparison.get("lastYearConsumption");

        double expectedLoadMoM = round((currentLoad - lastMonthLoad) / lastMonthLoad * 100);
        double expectedLoadYoY = round((currentLoad - lastYearLoad) / lastYearLoad * 100);

        assertEquals(expectedLoadMoM, comparison.get("consumptionMoM"),
            "用电量环比应等于(current-lastMonth)/lastMonth*100");
        assertEquals(expectedLoadYoY, comparison.get("consumptionYoY"),
            "用电量同比应等于(current-lastYear)/lastYear*100");

        double currentProfit = (double) comparison.get("currentProfit");
        double lastMonthProfit = (double) comparison.get("lastMonthProfit");
        double lastYearProfit = (double) comparison.get("lastYearProfit");

        double expectedProfitMoM = lastMonthProfit != 0
            ? round((currentProfit - lastMonthProfit) / Math.abs(lastMonthProfit) * 100) : 0;
        double expectedProfitYoY = lastYearProfit != 0
            ? round((currentProfit - lastYearProfit) / Math.abs(lastYearProfit) * 100) : 0;

        assertEquals(expectedProfitMoM, comparison.get("profitMoM"),
            "净收益环比应等于(current-lastMonth)/|lastMonth|*100");
        assertEquals(expectedProfitYoY, comparison.get("profitYoY"),
            "净收益同比应等于(current-lastYear)/|lastYear|*100");
    }

    private List<PvData> buildPvData(double powerKw, LocalDateTime recordTime) {
        PvData d = new PvData();
        d.setPower(BigDecimal.valueOf(powerKw));
        d.setRecordTime(recordTime);
        List<PvData> list = new ArrayList<>();
        list.add(d);
        return list;
    }

    private List<LoadData> buildLoadData(double powerKw, LocalDateTime recordTime) {
        LoadData d = new LoadData();
        d.setPower(BigDecimal.valueOf(powerKw));
        d.setRecordTime(recordTime);
        List<LoadData> list = new ArrayList<>();
        list.add(d);
        return list;
    }

    private List<WindData> buildWindData(double powerKw, LocalDateTime recordTime) {
        WindData d = new WindData();
        d.setPower(BigDecimal.valueOf(powerKw));
        d.setRecordTime(recordTime);
        List<WindData> list = new ArrayList<>();
        list.add(d);
        return list;
    }

    private List<GridStatus> buildGridData(double gridPowerKw, LocalDateTime recordTime) {
        GridStatus g = new GridStatus();
        g.setGridPower(BigDecimal.valueOf(gridPowerKw));
        g.setVoltage(BigDecimal.valueOf(380));
        g.setFrequency(BigDecimal.valueOf(50));
        g.setRecordTime(recordTime);
        List<GridStatus> list = new ArrayList<>();
        list.add(g);
        return list;
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
