package com.microgrid.service;

import com.microgrid.entity.*;
import com.microgrid.mapper.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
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

    private List<PvData> currentPvData = new ArrayList<>();
    private List<WindData> currentWindData = new ArrayList<>();
    private List<LoadData> currentLoadData = new ArrayList<>();
    private List<GridStatus> currentGridData = new ArrayList<>();

    private List<PvData> lastMonthPvData = new ArrayList<>();
    private List<WindData> lastMonthWindData = new ArrayList<>();
    private List<LoadData> lastMonthLoadData = new ArrayList<>();
    private List<GridStatus> lastMonthGridData = new ArrayList<>();

    private List<PvData> lastYearPvData = new ArrayList<>();
    private List<WindData> lastYearWindData = new ArrayList<>();
    private List<LoadData> lastYearLoadData = new ArrayList<>();
    private List<GridStatus> lastYearGridData = new ArrayList<>();

    @BeforeEach
    void setUp() {
        for (int day = 1; day <= 30; day++) {
            for (int hour = 0; hour < 24; hour++) {
                LocalDateTime curTime = LocalDateTime.of(TEST_YEAR, TEST_MONTH, day, hour, 0);
                LocalDateTime lmTime = LocalDateTime.of(TEST_YEAR, 5, Math.min(day, 31), hour, 0);
                LocalDateTime lyTime = LocalDateTime.of(TEST_YEAR - 1, 6, day, hour, 0);

                currentPvData.add(createPvData(curTime, 300));
                currentWindData.add(createWindData(curTime, 200));
                currentLoadData.add(createLoadData(curTime, 400));
                currentGridData.add(createGridStatus(curTime, 100));

                lastMonthPvData.add(createPvData(lmTime, 250));
                lastMonthWindData.add(createWindData(lmTime, 180));
                lastMonthLoadData.add(createLoadData(lmTime, 380));
                lastMonthGridData.add(createGridStatus(lmTime, 80));

                lastYearPvData.add(createPvData(lyTime, 200));
                lastYearWindData.add(createWindData(lyTime, 150));
                lastYearLoadData.add(createLoadData(lyTime, 350));
                lastYearGridData.add(createGridStatus(lyTime, 60));
            }
        }

        AtomicInteger pvCallCount = new AtomicInteger(0);
        when(pvDataMapper.selectList(any())).thenAnswer(invocation -> {
            int idx = pvCallCount.getAndIncrement() % 3;
            return switch (idx) {
                case 0 -> currentPvData;
                case 1 -> lastMonthPvData;
                default -> lastYearPvData;
            };
        });

        AtomicInteger windCallCount = new AtomicInteger(0);
        when(windDataMapper.selectList(any())).thenAnswer(invocation -> {
            int idx = windCallCount.getAndIncrement() % 3;
            return switch (idx) {
                case 0 -> currentWindData;
                case 1 -> lastMonthWindData;
                default -> lastYearWindData;
            };
        });

        AtomicInteger loadCallCount = new AtomicInteger(0);
        when(loadDataMapper.selectList(any())).thenAnswer(invocation -> {
            int idx = loadCallCount.getAndIncrement() % 3;
            return switch (idx) {
                case 0 -> currentLoadData;
                case 1 -> lastMonthLoadData;
                default -> lastYearLoadData;
            };
        });

        AtomicInteger gridCallCount = new AtomicInteger(0);
        when(gridStatusMapper.selectList(any())).thenAnswer(invocation -> {
            int idx = gridCallCount.getAndIncrement() % 3;
            return switch (idx) {
                case 0 -> currentGridData;
                case 1 -> lastMonthGridData;
                default -> lastYearGridData;
            };
        });

        when(batteryDataMapper.selectList(any())).thenReturn(List.of());
        when(dispatchRecordMapper.selectList(any())).thenReturn(List.of());
    }

    private PvData createPvData(LocalDateTime time, double power) {
        PvData pv = new PvData();
        pv.setRecordTime(time);
        pv.setPower(BigDecimal.valueOf(power));
        return pv;
    }

    private WindData createWindData(LocalDateTime time, double power) {
        WindData wind = new WindData();
        wind.setRecordTime(time);
        wind.setPower(BigDecimal.valueOf(power));
        return wind;
    }

    private LoadData createLoadData(LocalDateTime time, double power) {
        LoadData load = new LoadData();
        load.setRecordTime(time);
        load.setPower(BigDecimal.valueOf(power));
        return load;
    }

    private GridStatus createGridStatus(LocalDateTime time, double gridPower) {
        GridStatus grid = new GridStatus();
        grid.setRecordTime(time);
        grid.setGridPower(BigDecimal.valueOf(gridPower));
        grid.setVoltage(BigDecimal.valueOf(380));
        grid.setFrequency(BigDecimal.valueOf(50));
        return grid;
    }

    private Map<String, Object> getComparison() {
        Map<String, Object> report = reportService.generateMonthlyReport(TEST_YEAR, TEST_MONTH);
        return (Map<String, Object>) report.get("comparison");
    }

    @Test
    @DisplayName("月报对比分析应包含发电量的本期、上月、去年同期数值")
    void testComparisonContainsGenerationValues() {
        Map<String, Object> comparison = getComparison();

        assertNotNull(comparison);
        assertTrue(comparison.containsKey("currentGeneration"), "缺少currentGeneration字段");
        assertTrue(comparison.containsKey("lastMonthGeneration"), "缺少lastMonthGeneration字段");
        assertTrue(comparison.containsKey("lastYearGeneration"), "缺少lastYearGeneration字段");

        double currentGen = (double) comparison.get("currentGeneration");
        double lastMonthGen = (double) comparison.get("lastMonthGeneration");
        double lastYearGen = (double) comparison.get("lastYearGeneration");

        assertTrue(currentGen > 0, "当月发电量应大于0");
        assertTrue(lastMonthGen > 0, "上月发电量应大于0");
        assertTrue(lastYearGen > 0, "去年同期发电量应大于0");
    }

    @Test
    @DisplayName("月报对比分析应包含用电量的本期、上月、去年同期数值")
    void testComparisonContainsConsumptionValues() {
        Map<String, Object> comparison = getComparison();

        assertNotNull(comparison);
        assertTrue(comparison.containsKey("currentConsumption"), "缺少currentConsumption字段");
        assertTrue(comparison.containsKey("lastMonthConsumption"), "缺少lastMonthConsumption字段");
        assertTrue(comparison.containsKey("lastYearConsumption"), "缺少lastYearConsumption字段");

        double currentConsumption = (double) comparison.get("currentConsumption");
        double lastMonthConsumption = (double) comparison.get("lastMonthConsumption");
        double lastYearConsumption = (double) comparison.get("lastYearConsumption");

        assertTrue(currentConsumption > 0, "当月用电量应大于0");
        assertTrue(lastMonthConsumption > 0, "上月用电量应大于0");
        assertTrue(lastYearConsumption > 0, "去年同期用电量应大于0");
    }

    @Test
    @DisplayName("月报对比分析应包含净收益的本期、上月、去年同期数值")
    void testComparisonContainsProfitValues() {
        Map<String, Object> comparison = getComparison();

        assertNotNull(comparison);
        assertTrue(comparison.containsKey("currentProfit"), "缺少currentProfit字段");
        assertTrue(comparison.containsKey("lastMonthProfit"), "缺少lastMonthProfit字段");
        assertTrue(comparison.containsKey("lastYearProfit"), "缺少lastYearProfit字段");
    }

    @Test
    @DisplayName("发电量环比同比计算正确")
    void testGenerationMoMAndYoY() {
        Map<String, Object> comparison = getComparison();

        double currentGen = (double) comparison.get("currentGeneration");
        double lastMonthGen = (double) comparison.get("lastMonthGeneration");
        double lastYearGen = (double) comparison.get("lastYearGeneration");

        double expectedMoM = round2((currentGen - lastMonthGen) / lastMonthGen * 100);
        double expectedYoY = round2((currentGen - lastYearGen) / lastYearGen * 100);

        double actualMoM = (double) comparison.get("generationMoM");
        double actualYoY = (double) comparison.get("generationYoY");

        assertEquals(expectedMoM, actualMoM, 0.01, "发电量环比计算不正确");
        assertEquals(expectedYoY, actualYoY, 0.01, "发电量同比计算不正确");
    }

    @Test
    @DisplayName("用电量环比同比计算正确，字段名为consumptionMoM/consumptionYoY")
    void testConsumptionMoMAndYoY() {
        Map<String, Object> comparison = getComparison();

        assertFalse(comparison.containsKey("loadMoM"), "不应再使用loadMoM字段名");
        assertFalse(comparison.containsKey("loadYoY"), "不应再使用loadYoY字段名");
        assertTrue(comparison.containsKey("consumptionMoM"), "应使用consumptionMoM字段名");
        assertTrue(comparison.containsKey("consumptionYoY"), "应使用consumptionYoY字段名");

        double currentConsumption = (double) comparison.get("currentConsumption");
        double lastMonthConsumption = (double) comparison.get("lastMonthConsumption");
        double lastYearConsumption = (double) comparison.get("lastYearConsumption");

        double expectedMoM = round2((currentConsumption - lastMonthConsumption) / lastMonthConsumption * 100);
        double expectedYoY = round2((currentConsumption - lastYearConsumption) / lastYearConsumption * 100);

        double actualMoM = (double) comparison.get("consumptionMoM");
        double actualYoY = (double) comparison.get("consumptionYoY");

        assertEquals(expectedMoM, actualMoM, 0.01, "用电量环比计算不正确");
        assertEquals(expectedYoY, actualYoY, 0.01, "用电量同比计算不正确");
    }

    @Test
    @DisplayName("净收益环比同比计算正确")
    void testProfitMoMAndYoY() {
        Map<String, Object> comparison = getComparison();

        assertTrue(comparison.containsKey("profitMoM"), "缺少profitMoM字段");
        assertTrue(comparison.containsKey("profitYoY"), "缺少profitYoY字段");

        double currentProfit = (double) comparison.get("currentProfit");
        double lastMonthProfit = (double) comparison.get("lastMonthProfit");
        double lastYearProfit = (double) comparison.get("lastYearProfit");

        double actualMoM = (double) comparison.get("profitMoM");
        double actualYoY = (double) comparison.get("profitYoY");

        if (lastMonthProfit != 0) {
            double expectedMoM = round2((currentProfit - lastMonthProfit) / Math.abs(lastMonthProfit) * 100);
            assertEquals(expectedMoM, actualMoM, 0.01, "净收益环比计算不正确");
        }
        if (lastYearProfit != 0) {
            double expectedYoY = round2((currentProfit - lastYearProfit) / Math.abs(lastYearProfit) * 100);
            assertEquals(expectedYoY, actualYoY, 0.01, "净收益同比计算不正确");
        }
    }

    @Test
    @DisplayName("对比分析应包含全部15个字段")
    void testComparisonFieldCompleteness() {
        Map<String, Object> comparison = getComparison();

        String[] expectedFields = {
            "currentGeneration", "lastMonthGeneration", "lastYearGeneration",
            "generationMoM", "generationYoY",
            "currentConsumption", "lastMonthConsumption", "lastYearConsumption",
            "consumptionMoM", "consumptionYoY",
            "currentProfit", "lastMonthProfit", "lastYearProfit",
            "profitMoM", "profitYoY"
        };

        for (String field : expectedFields) {
            assertTrue(comparison.containsKey(field), "缺少字段: " + field);
        }
        assertEquals(expectedFields.length, comparison.size(),
            "comparison字段数量不匹配，期望" + expectedFields.length + "个");
    }

    @Test
    @DisplayName("当上月或去年同期无数据时环比同比应为0")
    void testComparisonWithZeroBasePeriod() {
        when(pvDataMapper.selectList(any())).thenReturn(List.of());
        when(windDataMapper.selectList(any())).thenReturn(List.of());
        when(loadDataMapper.selectList(any())).thenReturn(List.of());
        when(gridStatusMapper.selectList(any())).thenReturn(List.of());

        Map<String, Object> report = reportService.generateMonthlyReport(TEST_YEAR, TEST_MONTH);
        Map<String, Object> comparison = (Map<String, Object>) report.get("comparison");

        assertEquals(0.0, (double) comparison.get("generationMoM"), "无数据时发电量环比应为0");
        assertEquals(0.0, (double) comparison.get("generationYoY"), "无数据时发电量同比应为0");
        assertEquals(0.0, (double) comparison.get("consumptionMoM"), "无数据时用电量环比应为0");
        assertEquals(0.0, (double) comparison.get("consumptionYoY"), "无数据时用电量同比应为0");
        assertEquals(0.0, (double) comparison.get("profitMoM"), "无数据时净收益环比应为0");
        assertEquals(0.0, (double) comparison.get("profitYoY"), "无数据时净收益同比应为0");
    }

    private double round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
