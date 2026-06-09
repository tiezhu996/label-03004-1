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

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("报告服务单元测试")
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

    private List<PvData> createPvData(LocalDateTime start, LocalDateTime end, double powerKw) {
        List<PvData> list = new ArrayList<>();
        LocalDateTime time = start;
        int count = 0;
        while (time.isBefore(end) && count < 100) {
            PvData data = new PvData();
            data.setPower(BigDecimal.valueOf(powerKw));
            data.setRecordTime(time);
            list.add(data);
            time = time.plusMinutes(60);
            count++;
        }
        return list;
    }

    private List<WindData> createWindData(LocalDateTime start, LocalDateTime end, double powerKw) {
        List<WindData> list = new ArrayList<>();
        LocalDateTime time = start;
        int count = 0;
        while (time.isBefore(end) && count < 100) {
            WindData data = new WindData();
            data.setPower(BigDecimal.valueOf(powerKw));
            data.setRecordTime(time);
            list.add(data);
            time = time.plusMinutes(60);
            count++;
        }
        return list;
    }

    private List<LoadData> createLoadData(LocalDateTime start, LocalDateTime end, double powerKw) {
        List<LoadData> list = new ArrayList<>();
        LocalDateTime time = start;
        int count = 0;
        while (time.isBefore(end) && count < 100) {
            LoadData data = new LoadData();
            data.setPower(BigDecimal.valueOf(powerKw));
            data.setRecordTime(time);
            list.add(data);
            time = time.plusMinutes(60);
            count++;
        }
        return list;
    }

    private List<GridStatus> createGridData(LocalDateTime start, LocalDateTime end, double gridPowerKw) {
        List<GridStatus> list = new ArrayList<>();
        LocalDateTime time = start;
        int count = 0;
        while (time.isBefore(end) && count < 100) {
            GridStatus data = new GridStatus();
            data.setGridPower(BigDecimal.valueOf(gridPowerKw));
            data.setVoltage(BigDecimal.valueOf(380));
            data.setFrequency(BigDecimal.valueOf(50));
            data.setRecordTime(time);
            list.add(data);
            time = time.plusMinutes(60);
            count++;
        }
        return list;
    }

    private List<BatteryData> createBatteryData(LocalDateTime start, LocalDateTime end) {
        List<BatteryData> list = new ArrayList<>();
        LocalDateTime time = start;
        int count = 0;
        while (time.isBefore(end) && count < 100) {
            BatteryData data = new BatteryData();
            data.setPower(BigDecimal.ZERO);
            data.setSoc(BigDecimal.valueOf(0.5));
            data.setRecordTime(time);
            list.add(data);
            time = time.plusMinutes(60);
            count++;
        }
        return list;
    }

    @Test
    @DisplayName("月报对比分析 - 验证所有字段都存在且不为空")
    void testMonthlyReportComparisonFieldsExist() throws Exception {
        int testYear = 2024;
        int testMonth = 6;

        when(pvDataMapper.selectList(any())).thenAnswer(invocation -> {
            com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<PvData> wrapper = invocation.getArgument(0);
            return createPvData(LocalDateTime.of(2024, 6, 1, 0, 0), LocalDateTime.of(2024, 6, 2, 0, 0), 100);
        });

        when(windDataMapper.selectList(any())).thenAnswer(invocation -> 
            createWindData(LocalDateTime.of(2024, 6, 1, 0, 0), LocalDateTime.of(2024, 6, 2, 0, 0), 50));

        when(loadDataMapper.selectList(any())).thenAnswer(invocation -> 
            createLoadData(LocalDateTime.of(2024, 6, 1, 0, 0), LocalDateTime.of(2024, 6, 2, 0, 0), 200));

        when(gridStatusMapper.selectList(any())).thenAnswer(invocation -> 
            createGridData(LocalDateTime.of(2024, 6, 1, 0, 0), LocalDateTime.of(2024, 6, 2, 0, 0), 50));

        when(batteryDataMapper.selectList(any())).thenAnswer(invocation -> 
            createBatteryData(LocalDateTime.of(2024, 6, 1, 0, 0), LocalDateTime.of(2024, 6, 2, 0, 0)));

        when(dispatchRecordMapper.selectList(any())).thenReturn(new ArrayList<>());

        Map<String, Object> report = reportService.generateMonthlyReport(testYear, testMonth);

        assertNotNull(report, "月报数据不应为空");
        assertNotNull(report.get("comparison"), "对比分析数据不应为空");

        Map<String, Object> comparison = (Map<String, Object>) report.get("comparison");

        assertNotNull(comparison.get("currentGeneration"), "当期发电量不应为空");
        assertNotNull(comparison.get("lastMonthGeneration"), "上月发电量不应为空");
        assertNotNull(comparison.get("lastYearGeneration"), "去年同期发电量不应为空");
        assertNotNull(comparison.get("generationMoM"), "发电量环比不应为空");
        assertNotNull(comparison.get("generationYoY"), "发电量同比不应为空");

        assertNotNull(comparison.get("currentConsumption"), "当期用电量不应为空");
        assertNotNull(comparison.get("lastMonthConsumption"), "上月用电量不应为空");
        assertNotNull(comparison.get("lastYearConsumption"), "去年同期用电量不应为空");
        assertNotNull(comparison.get("consumptionMoM"), "用电量环比不应为空");
        assertNotNull(comparison.get("consumptionYoY"), "用电量同比不应为空");

        assertNotNull(comparison.get("currentProfit"), "当期净收益不应为空");
        assertNotNull(comparison.get("lastMonthProfit"), "上月净收益不应为空");
        assertNotNull(comparison.get("lastYearProfit"), "去年同期净收益不应为空");
        assertNotNull(comparison.get("profitMoM"), "净收益环比不应为空");
        assertNotNull(comparison.get("profitYoY"), "净收益同比不应为空");

        assertTrue(comparison.get("currentGeneration") instanceof Double, "当期发电量应为Double类型");
        assertTrue(comparison.get("currentConsumption") instanceof Double, "当期用电量应为Double类型");
        assertTrue(comparison.get("currentProfit") instanceof Double, "当期净收益应为Double类型");
        assertTrue(comparison.get("generationMoM") instanceof Double, "发电量环比应为Double类型");
        assertTrue(comparison.get("consumptionMoM") instanceof Double, "用电量环比应为Double类型");
        assertTrue(comparison.get("profitMoM") instanceof Double, "净收益环比应为Double类型");
    }

    @Test
    @DisplayName("月报对比分析 - 验证字段命名与前端一致")
    void testMonthlyReportComparisonFieldNamesMatchFrontend() throws Exception {
        when(pvDataMapper.selectList(any())).thenReturn(new ArrayList<>());
        when(windDataMapper.selectList(any())).thenReturn(new ArrayList<>());
        when(loadDataMapper.selectList(any())).thenReturn(new ArrayList<>());
        when(gridStatusMapper.selectList(any())).thenReturn(new ArrayList<>());
        when(batteryDataMapper.selectList(any())).thenReturn(new ArrayList<>());
        when(dispatchRecordMapper.selectList(any())).thenReturn(new ArrayList<>());

        Map<String, Object> report = reportService.generateMonthlyReport(2024, 6);
        Map<String, Object> comparison = (Map<String, Object>) report.get("comparison");

        List<String> expectedKeys = List.of(
            "currentGeneration", "lastMonthGeneration", "lastYearGeneration",
            "generationMoM", "generationYoY",
            "currentConsumption", "lastMonthConsumption", "lastYearConsumption",
            "consumptionMoM", "consumptionYoY",
            "currentProfit", "lastMonthProfit", "lastYearProfit",
            "profitMoM", "profitYoY"
        );

        for (String key : expectedKeys) {
            assertTrue(comparison.containsKey(key), "缺少必要字段: " + key);
        }

        assertFalse(comparison.containsKey("loadMoM"), "不应存在旧字段 loadMoM，应使用 consumptionMoM");
        assertFalse(comparison.containsKey("loadYoY"), "不应存在旧字段 loadYoY，应使用 consumptionYoY");
    }

    @Test
    @DisplayName("发电量统计计算验证")
    void testCalculateGenerationStats() throws Exception {
        LocalDateTime start = LocalDateTime.of(2024, 6, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2024, 6, 1, 2, 0);

        List<PvData> pvList = createPvData(start, end, 60);
        List<WindData> windList = createWindData(start, end, 30);

        when(pvDataMapper.selectList(any())).thenReturn(pvList);
        when(windDataMapper.selectList(any())).thenReturn(windList);

        Method method = ReportService.class.getDeclaredMethod("calculateGenerationStats", LocalDateTime.class, LocalDateTime.class);
        method.setAccessible(true);
        Map<String, Object> result = (Map<String, Object>) method.invoke(reportService, start, end);

        assertNotNull(result.get("totalEnergy"));
        assertTrue((Double) result.get("totalEnergy") > 0);
        assertNotNull(result.get("pvEnergy"));
        assertNotNull(result.get("windEnergy"));
    }

    @Test
    @DisplayName("用电量统计计算验证")
    void testCalculateLoadStats() throws Exception {
        LocalDateTime start = LocalDateTime.of(2024, 6, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2024, 6, 1, 2, 0);

        List<LoadData> loadList = createLoadData(start, end, 100);

        when(loadDataMapper.selectList(any())).thenReturn(loadList);

        Method method = ReportService.class.getDeclaredMethod("calculateLoadStats", LocalDateTime.class, LocalDateTime.class);
        method.setAccessible(true);
        Map<String, Object> result = (Map<String, Object>) method.invoke(reportService, start, end);

        assertNotNull(result.get("totalEnergy"));
        assertTrue((Double) result.get("totalEnergy") > 0);
        assertNotNull(result.get("peakPower"));
        assertNotNull(result.get("avgPower"));
    }
}
