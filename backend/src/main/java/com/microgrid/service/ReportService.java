package com.microgrid.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.microgrid.entity.*;
import com.microgrid.mapper.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 运行报告服务 - 提供日报、月报生成和数据分析功能
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {

    private final PvDataMapper pvDataMapper;
    private final WindDataMapper windDataMapper;
    private final BatteryDataMapper batteryDataMapper;
    private final LoadDataMapper loadDataMapper;
    private final GridStatusMapper gridStatusMapper;
    private final DispatchRecordMapper dispatchRecordMapper;

    // 电价配置
    private static final double PEAK_PRICE = 1.2;
    private static final double NORMAL_PRICE = 0.8;
    private static final double VALLEY_PRICE = 0.4;

    /**
     * 生成日报数据
     */
    public Map<String, Object> generateDailyReport(LocalDate date) {
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = date.atTime(LocalTime.MAX);

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("reportType", "DAILY");
        report.put("reportDate", date.toString());
        report.put("period", date.toString());
        report.put("generatedAt", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        // 1. 发电统计
        Map<String, Object> generation = calculateGenerationStats(start, end);
        report.put("generation", generation);

        // 2. 负载统计
        Map<String, Object> load = calculateLoadStats(start, end);
        report.put("load", load);

        // 3. 储能统计
        Map<String, Object> battery = calculateBatteryStats(start, end);
        report.put("battery", battery);

        // 4. 电网交互统计
        Map<String, Object> grid = calculateGridStats(start, end);
        report.put("grid", grid);

        // 5. 经济效益分析
        Map<String, Object> economic = calculateEconomicAnalysis(start, end, generation, load, grid);
        report.put("economic", economic);

        // 6. 效率分析
        Map<String, Object> efficiency = calculateEfficiencyAnalysis(generation, load, battery);
        report.put("efficiency", efficiency);

        // 7. 调度记录统计
        Map<String, Object> dispatch = calculateDispatchStats(start, end);
        report.put("dispatch", dispatch);

        return report;
    }

    /**
     * 生成月报数据
     */
    public Map<String, Object> generateMonthlyReport(int year, int month) {
        LocalDate startDate = LocalDate.of(year, month, 1);
        LocalDate endDate = startDate.plusMonths(1).minusDays(1);
        LocalDateTime start = startDate.atStartOfDay();
        LocalDateTime end = endDate.atTime(LocalTime.MAX);

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("reportType", "MONTHLY");
        report.put("year", year);
        report.put("month", month);
        report.put("period", year + "年" + month + "月");
        report.put("generatedAt", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        // 基础统计
        report.put("generation", calculateGenerationStats(start, end));
        report.put("load", calculateLoadStats(start, end));
        report.put("battery", calculateBatteryStats(start, end));
        report.put("grid", calculateGridStats(start, end));

        // 经济效益
        Map<String, Object> generation = (Map<String, Object>) report.get("generation");
        Map<String, Object> load = (Map<String, Object>) report.get("load");
        Map<String, Object> grid = (Map<String, Object>) report.get("grid");
        report.put("economic", calculateEconomicAnalysis(start, end, generation, load, grid));

        // 同比环比分析
        report.put("comparison", calculateComparison(year, month));

        // 日均数据趋势
        report.put("dailyTrend", calculateDailyTrend(startDate, endDate));

        return report;
    }

    /**
     * 发电统计
     */
    private Map<String, Object> calculateGenerationStats(LocalDateTime start, LocalDateTime end) {
        Map<String, Object> stats = new LinkedHashMap<>();

        // 光伏发电量
        List<PvData> pvDataList = pvDataMapper.selectList(
                new LambdaQueryWrapper<PvData>()
                        .ge(PvData::getRecordTime, start)
                        .le(PvData::getRecordTime, end));
        double pvEnergy = pvDataList.stream()
                .mapToDouble(d -> d.getPower().doubleValue() / 60.0) // kWh (假设每分钟采集一次)
                .sum();
        double pvPeakPower = pvDataList.stream()
                .mapToDouble(d -> d.getPower().doubleValue())
                .max().orElse(0);
        double pvAvgPower = pvDataList.stream()
                .mapToDouble(d -> d.getPower().doubleValue())
                .average().orElse(0);

        // 风电发电量
        List<WindData> windDataList = windDataMapper.selectList(
                new LambdaQueryWrapper<WindData>()
                        .ge(WindData::getRecordTime, start)
                        .le(WindData::getRecordTime, end));
        double windEnergy = windDataList.stream()
                .mapToDouble(d -> d.getPower().doubleValue() / 60.0)
                .sum();
        double windPeakPower = windDataList.stream()
                .mapToDouble(d -> d.getPower().doubleValue())
                .max().orElse(0);
        double windAvgPower = windDataList.stream()
                .mapToDouble(d -> d.getPower().doubleValue())
                .average().orElse(0);

        stats.put("pvEnergy", round(pvEnergy));
        stats.put("pvPeakPower", round(pvPeakPower));
        stats.put("pvAvgPower", round(pvAvgPower));
        stats.put("windEnergy", round(windEnergy));
        stats.put("windPeakPower", round(windPeakPower));
        stats.put("windAvgPower", round(windAvgPower));
        stats.put("totalEnergy", round(pvEnergy + windEnergy));
        stats.put("pvRatio", pvEnergy + windEnergy > 0 ? round(pvEnergy / (pvEnergy + windEnergy) * 100) : 0);
        stats.put("windRatio", pvEnergy + windEnergy > 0 ? round(windEnergy / (pvEnergy + windEnergy) * 100) : 0);

        return stats;
    }

    /**
     * 负载统计
     */
    private Map<String, Object> calculateLoadStats(LocalDateTime start, LocalDateTime end) {
        Map<String, Object> stats = new LinkedHashMap<>();

        List<LoadData> loadDataList = loadDataMapper.selectList(
                new LambdaQueryWrapper<LoadData>()
                        .ge(LoadData::getRecordTime, start)
                        .le(LoadData::getRecordTime, end));

        double totalEnergy = loadDataList.stream()
                .mapToDouble(d -> d.getPower().doubleValue() / 60.0)
                .sum();
        double peakPower = loadDataList.stream()
                .mapToDouble(d -> d.getPower().doubleValue())
                .max().orElse(0);
        double avgPower = loadDataList.stream()
                .mapToDouble(d -> d.getPower().doubleValue())
                .average().orElse(0);
        double minPower = loadDataList.stream()
                .mapToDouble(d -> d.getPower().doubleValue())
                .min().orElse(0);

        // 负载率 = 平均功率 / 峰值功率
        double loadFactor = peakPower > 0 ? avgPower / peakPower * 100 : 0;

        stats.put("totalEnergy", round(totalEnergy));
        stats.put("peakPower", round(peakPower));
        stats.put("avgPower", round(avgPower));
        stats.put("minPower", round(minPower));
        stats.put("loadFactor", round(loadFactor));

        return stats;
    }

    /**
     * 储能统计
     */
    private Map<String, Object> calculateBatteryStats(LocalDateTime start, LocalDateTime end) {
        Map<String, Object> stats = new LinkedHashMap<>();

        List<BatteryData> batteryDataList = batteryDataMapper.selectList(
                new LambdaQueryWrapper<BatteryData>()
                        .ge(BatteryData::getRecordTime, start)
                        .le(BatteryData::getRecordTime, end));

        double chargeEnergy = batteryDataList.stream()
                .filter(d -> d.getPower().doubleValue() > 0)
                .mapToDouble(d -> d.getPower().doubleValue() / 60.0)
                .sum();
        double dischargeEnergy = batteryDataList.stream()
                .filter(d -> d.getPower().doubleValue() < 0)
                .mapToDouble(d -> Math.abs(d.getPower().doubleValue()) / 60.0)
                .sum();
        double avgSoc = batteryDataList.stream()
                .mapToDouble(d -> d.getSoc().doubleValue())
                .average().orElse(0);
        int chargeCycles = (int) batteryDataList.stream()
                .filter(d -> d.getPower().doubleValue() > 0)
                .count() / 12; // 简化计算

        // 储能效率 = 放电量 / 充电量
        double efficiency = chargeEnergy > 0 ? dischargeEnergy / chargeEnergy * 100 : 0;

        stats.put("chargeEnergy", round(chargeEnergy));
        stats.put("dischargeEnergy", round(dischargeEnergy));
        stats.put("avgSoc", round(avgSoc * 100));
        stats.put("chargeCycles", chargeCycles);
        stats.put("roundTripEfficiency", round(efficiency));

        return stats;
    }

    /**
     * 电网交互统计
     */
    private Map<String, Object> calculateGridStats(LocalDateTime start, LocalDateTime end) {
        Map<String, Object> stats = new LinkedHashMap<>();

        List<GridStatus> gridStatusList = gridStatusMapper.selectList(
                new LambdaQueryWrapper<GridStatus>()
                        .ge(GridStatus::getRecordTime, start)
                        .le(GridStatus::getRecordTime, end));

        double importEnergy = gridStatusList.stream()
                .filter(d -> d.getGridPower().doubleValue() > 0)
                .mapToDouble(d -> d.getGridPower().doubleValue() / 60.0)
                .sum();
        double exportEnergy = gridStatusList.stream()
                .filter(d -> d.getGridPower().doubleValue() < 0)
                .mapToDouble(d -> Math.abs(d.getGridPower().doubleValue()) / 60.0)
                .sum();
        double avgVoltage = gridStatusList.stream()
                .mapToDouble(d -> d.getVoltage().doubleValue())
                .average().orElse(380);
        double avgFrequency = gridStatusList.stream()
                .mapToDouble(d -> d.getFrequency().doubleValue())
                .average().orElse(50);

        // 电压合格率
        long voltageQualified = gridStatusList.stream()
                .filter(d -> d.getVoltage().doubleValue() >= 361 && d.getVoltage().doubleValue() <= 399)
                .count();
        double voltageQualifyRate = gridStatusList.size() > 0 ? (double) voltageQualified / gridStatusList.size() * 100
                : 100;

        // 频率合格率
        long freqQualified = gridStatusList.stream()
                .filter(d -> d.getFrequency().doubleValue() >= 49.8 && d.getFrequency().doubleValue() <= 50.2)
                .count();
        double freqQualifyRate = gridStatusList.size() > 0 ? (double) freqQualified / gridStatusList.size() * 100 : 100;

        stats.put("importEnergy", round(importEnergy));
        stats.put("exportEnergy", round(exportEnergy));
        stats.put("netImport", round(importEnergy - exportEnergy));
        stats.put("avgVoltage", round(avgVoltage));
        stats.put("avgFrequency", round(avgFrequency));
        stats.put("voltageQualifyRate", round(voltageQualifyRate));
        stats.put("frequencyQualifyRate", round(freqQualifyRate));

        return stats;
    }

    /**
     * 经济效益分析
     */
    private Map<String, Object> calculateEconomicAnalysis(LocalDateTime start, LocalDateTime end,
            Map<String, Object> generation, Map<String, Object> load, Map<String, Object> grid) {
        Map<String, Object> economic = new LinkedHashMap<>();

        double totalGeneration = (double) generation.get("totalEnergy");
        double totalLoad = (double) load.get("totalEnergy");
        double importEnergy = (double) grid.get("importEnergy");
        double exportEnergy = (double) grid.get("exportEnergy");

        // 购电成本（按时段电价计算）
        List<GridStatus> gridStatusList = gridStatusMapper.selectList(
                new LambdaQueryWrapper<GridStatus>()
                        .ge(GridStatus::getRecordTime, start)
                        .le(GridStatus::getRecordTime, end));

        double importCost = 0;
        double exportRevenue = 0;
        for (GridStatus gs : gridStatusList) {
            int hour = gs.getRecordTime().getHour();
            double price = getElectricityPrice(hour);
            double power = gs.getGridPower().doubleValue() / 60.0; // kWh
            if (power > 0) {
                importCost += power * price;
            } else {
                exportRevenue += Math.abs(power) * price * 0.8; // 上网电价按80%计算
            }
        }

        // 自发自用节省成本
        double selfConsumedEnergy = Math.min(totalGeneration, totalLoad);
        double selfConsumeSaving = selfConsumedEnergy * NORMAL_PRICE;

        // 总经济效益
        double totalBenefit = selfConsumeSaving + exportRevenue - importCost;

        // 自给率
        double selfSufficiencyRate = totalLoad > 0 ? Math.min(100, totalGeneration / totalLoad * 100) : 100;

        economic.put("importCost", round(importCost));
        economic.put("exportRevenue", round(exportRevenue));
        economic.put("selfConsumeSaving", round(selfConsumeSaving));
        economic.put("totalBenefit", round(totalBenefit));
        economic.put("selfSufficiencyRate", round(selfSufficiencyRate));
        economic.put("avgElectricityPrice", round(importEnergy > 0 ? importCost / importEnergy : NORMAL_PRICE));

        return economic;
    }

    /**
     * 效率分析
     */
    private Map<String, Object> calculateEfficiencyAnalysis(Map<String, Object> generation,
            Map<String, Object> load, Map<String, Object> battery) {
        Map<String, Object> efficiency = new LinkedHashMap<>();

        double totalGeneration = (double) generation.get("totalEnergy");
        double totalLoad = (double) load.get("totalEnergy");
        double chargeEnergy = (double) battery.get("chargeEnergy");
        double dischargeEnergy = (double) battery.get("dischargeEnergy");

        // 能源利用率 = (负载消耗 + 储能充电 + 售电) / 总发电
        double energyUtilization = totalGeneration > 0
                ? Math.min(100, (totalLoad + chargeEnergy) / totalGeneration * 100)
                : 0;

        // 可再生能源渗透率 = 可再生能源发电 / 总负载
        double renewablePenetration = totalLoad > 0 ? Math.min(100, totalGeneration / totalLoad * 100) : 0;

        // 储能利用率
        double batteryUtilization = chargeEnergy > 0 ? dischargeEnergy / chargeEnergy * 100 : 0;

        efficiency.put("energyUtilization", round(energyUtilization));
        efficiency.put("renewablePenetration", round(renewablePenetration));
        efficiency.put("batteryUtilization", round(batteryUtilization));
        efficiency.put("pvCapacityFactor", round((double) generation.get("pvAvgPower") / 1000 * 100)); // 假设1MW容量
        efficiency.put("windCapacityFactor", round((double) generation.get("windAvgPower") / 1400 * 100)); // 假设1.4MW容量

        return efficiency;
    }

    /**
     * 调度记录统计
     */
    private Map<String, Object> calculateDispatchStats(LocalDateTime start, LocalDateTime end) {
        Map<String, Object> stats = new LinkedHashMap<>();

        List<DispatchRecord> records = dispatchRecordMapper.selectList(
                new LambdaQueryWrapper<DispatchRecord>()
                        .ge(DispatchRecord::getCreateTime, start)
                        .le(DispatchRecord::getCreateTime, end));

        Map<String, Long> byAction = records.stream()
                .collect(Collectors.groupingBy(DispatchRecord::getAction, Collectors.counting()));

        stats.put("totalDispatch", records.size());
        stats.put("chargeCount", byAction.getOrDefault("CHARGE", 0L));
        stats.put("dischargeCount", byAction.getOrDefault("DISCHARGE", 0L));
        stats.put("loadShedCount",
                byAction.getOrDefault("SHED", 0L) + byAction.getOrDefault("DEMAND_RESPONSE_SHED", 0L));
        stats.put("loadRestoreCount",
                byAction.getOrDefault("RESTORE", 0L) + byAction.getOrDefault("DEMAND_RESPONSE_RESTORE", 0L));

        return stats;
    }

    /**
     * 同比环比分析
     */
    private Map<String, Object> calculateComparison(int year, int month) {
        Map<String, Object> comparison = new LinkedHashMap<>();

        LocalDate currentStart = LocalDate.of(year, month, 1);
        LocalDate currentEnd = currentStart.plusMonths(1).minusDays(1);
        Map<String, Object> currentGen = calculateGenerationStats(
                currentStart.atStartOfDay(), currentEnd.atTime(LocalTime.MAX));
        Map<String, Object> currentLoad = calculateLoadStats(
                currentStart.atStartOfDay(), currentEnd.atTime(LocalTime.MAX));
        Map<String, Object> currentGrid = calculateGridStats(
                currentStart.atStartOfDay(), currentEnd.atTime(LocalTime.MAX));
        Map<String, Object> currentEconomic = calculateEconomicAnalysis(
                currentStart.atStartOfDay(), currentEnd.atTime(LocalTime.MAX), currentGen, currentLoad, currentGrid);

        LocalDate lastMonthStart = currentStart.minusMonths(1);
        LocalDate lastMonthEnd = lastMonthStart.plusMonths(1).minusDays(1);
        Map<String, Object> lastMonthGen = calculateGenerationStats(
                lastMonthStart.atStartOfDay(), lastMonthEnd.atTime(LocalTime.MAX));
        Map<String, Object> lastMonthLoad = calculateLoadStats(
                lastMonthStart.atStartOfDay(), lastMonthEnd.atTime(LocalTime.MAX));
        Map<String, Object> lastMonthGrid = calculateGridStats(
                lastMonthStart.atStartOfDay(), lastMonthEnd.atTime(LocalTime.MAX));
        Map<String, Object> lastMonthEconomic = calculateEconomicAnalysis(
                lastMonthStart.atStartOfDay(), lastMonthEnd.atTime(LocalTime.MAX), lastMonthGen, lastMonthLoad,
                lastMonthGrid);

        LocalDate lastYearStart = currentStart.minusYears(1);
        LocalDate lastYearEnd = lastYearStart.plusMonths(1).minusDays(1);
        Map<String, Object> lastYearGen = calculateGenerationStats(
                lastYearStart.atStartOfDay(), lastYearEnd.atTime(LocalTime.MAX));
        Map<String, Object> lastYearLoad = calculateLoadStats(
                lastYearStart.atStartOfDay(), lastYearEnd.atTime(LocalTime.MAX));
        Map<String, Object> lastYearGrid = calculateGridStats(
                lastYearStart.atStartOfDay(), lastYearEnd.atTime(LocalTime.MAX));
        Map<String, Object> lastYearEconomic = calculateEconomicAnalysis(
                lastYearStart.atStartOfDay(), lastYearEnd.atTime(LocalTime.MAX), lastYearGen, lastYearLoad,
                lastYearGrid);

        double currentGenEnergy = (double) currentGen.get("totalEnergy");
        double lastMonthGenEnergy = (double) lastMonthGen.get("totalEnergy");
        double lastYearGenEnergy = (double) lastYearGen.get("totalEnergy");

        double currentLoadEnergy = (double) currentLoad.get("totalEnergy");
        double lastMonthLoadEnergy = (double) lastMonthLoad.get("totalEnergy");
        double lastYearLoadEnergy = (double) lastYearLoad.get("totalEnergy");

        double currentProfit = (double) currentEconomic.get("totalBenefit");
        double lastMonthProfit = (double) lastMonthEconomic.get("totalBenefit");
        double lastYearProfit = (double) lastYearEconomic.get("totalBenefit");

        comparison.put("currentGeneration", round(currentGenEnergy));
        comparison.put("lastMonthGeneration", round(lastMonthGenEnergy));
        comparison.put("lastYearGeneration", round(lastYearGenEnergy));
        comparison.put("generationMoM",
                lastMonthGenEnergy > 0 ? round((currentGenEnergy - lastMonthGenEnergy) / lastMonthGenEnergy * 100) : 0);
        comparison.put("generationYoY",
                lastYearGenEnergy > 0 ? round((currentGenEnergy - lastYearGenEnergy) / lastYearGenEnergy * 100) : 0);

        comparison.put("currentConsumption", round(currentLoadEnergy));
        comparison.put("lastMonthConsumption", round(lastMonthLoadEnergy));
        comparison.put("lastYearConsumption", round(lastYearLoadEnergy));
        comparison.put("consumptionMoM",
                lastMonthLoadEnergy > 0 ? round((currentLoadEnergy - lastMonthLoadEnergy) / lastMonthLoadEnergy * 100)
                        : 0);
        comparison.put("consumptionYoY",
                lastYearLoadEnergy > 0 ? round((currentLoadEnergy - lastYearLoadEnergy) / lastYearLoadEnergy * 100)
                        : 0);

        comparison.put("currentProfit", round(currentProfit));
        comparison.put("lastMonthProfit", round(lastMonthProfit));
        comparison.put("lastYearProfit", round(lastYearProfit));
        comparison.put("profitMoM",
                lastMonthProfit != 0 ? round((currentProfit - lastMonthProfit) / Math.abs(lastMonthProfit) * 100) : 0);
        comparison.put("profitYoY",
                lastYearProfit != 0 ? round((currentProfit - lastYearProfit) / Math.abs(lastYearProfit) * 100) : 0);

        return comparison;
    }

    /**
     * 日均趋势
     */
    private List<Map<String, Object>> calculateDailyTrend(LocalDate startDate, LocalDate endDate) {
        List<Map<String, Object>> trend = new ArrayList<>();
        LocalDate date = startDate;

        while (!date.isAfter(endDate)) {
            LocalDateTime dayStart = date.atStartOfDay();
            LocalDateTime dayEnd = date.atTime(LocalTime.MAX);

            Map<String, Object> dayData = new LinkedHashMap<>();
            dayData.put("date", date.toString());

            Map<String, Object> gen = calculateGenerationStats(dayStart, dayEnd);
            Map<String, Object> load = calculateLoadStats(dayStart, dayEnd);

            dayData.put("generation", gen.get("totalEnergy"));
            dayData.put("load", load.get("totalEnergy"));

            trend.add(dayData);
            date = date.plusDays(1);
        }

        return trend;
    }

    /**
     * 导出Excel报告
     */
    public byte[] exportToExcel(Map<String, Object> reportData) throws Exception {
        try (Workbook workbook = new XSSFWorkbook()) {
            // 创建样式
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.LIGHT_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            // 概览Sheet
            Sheet overviewSheet = workbook.createSheet("运行概览");
            createOverviewSheet(overviewSheet, reportData, headerStyle);

            // 发电统计Sheet
            Sheet genSheet = workbook.createSheet("发电统计");
            createGenerationSheet(genSheet, (Map<String, Object>) reportData.get("generation"), headerStyle);

            // 负载统计Sheet
            Sheet loadSheet = workbook.createSheet("负载统计");
            createLoadSheet(loadSheet, (Map<String, Object>) reportData.get("load"), headerStyle);

            // 经济分析Sheet
            Sheet economicSheet = workbook.createSheet("经济分析");
            createEconomicSheet(economicSheet, (Map<String, Object>) reportData.get("economic"), headerStyle);

            // 效率分析Sheet
            Sheet efficiencySheet = workbook.createSheet("效率分析");
            createEfficiencySheet(efficiencySheet, (Map<String, Object>) reportData.get("efficiency"), headerStyle);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private void createOverviewSheet(Sheet sheet, Map<String, Object> data, CellStyle headerStyle) {
        int rowNum = 0;

        Row titleRow = sheet.createRow(rowNum++);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue("微网系统运行报告");
        titleCell.setCellStyle(headerStyle);

        rowNum++;
        addRow(sheet, rowNum++, "报告类型", data.get("reportType").toString());
        addRow(sheet, rowNum++, "生成时间", data.get("generatedAt").toString());

        if (data.containsKey("reportDate")) {
            addRow(sheet, rowNum++, "报告日期", data.get("reportDate").toString());
        } else {
            addRow(sheet, rowNum++, "报告年月", data.get("year") + "-" + data.get("month"));
        }

        sheet.autoSizeColumn(0);
        sheet.autoSizeColumn(1);
    }

    private void createGenerationSheet(Sheet sheet, Map<String, Object> data, CellStyle headerStyle) {
        int rowNum = 0;

        Row headerRow = sheet.createRow(rowNum++);
        createHeaderCell(headerRow, 0, "指标", headerStyle);
        createHeaderCell(headerRow, 1, "数值", headerStyle);
        createHeaderCell(headerRow, 2, "单位", headerStyle);

        addRow(sheet, rowNum++, "光伏发电量", data.get("pvEnergy"), "kWh");
        addRow(sheet, rowNum++, "光伏峰值功率", data.get("pvPeakPower"), "kW");
        addRow(sheet, rowNum++, "光伏平均功率", data.get("pvAvgPower"), "kW");
        addRow(sheet, rowNum++, "风电发电量", data.get("windEnergy"), "kWh");
        addRow(sheet, rowNum++, "风电峰值功率", data.get("windPeakPower"), "kW");
        addRow(sheet, rowNum++, "风电平均功率", data.get("windAvgPower"), "kW");
        addRow(sheet, rowNum++, "总发电量", data.get("totalEnergy"), "kWh");
        addRow(sheet, rowNum++, "光伏占比", data.get("pvRatio"), "%");
        addRow(sheet, rowNum++, "风电占比", data.get("windRatio"), "%");

        for (int i = 0; i < 3; i++)
            sheet.autoSizeColumn(i);
    }

    private void createLoadSheet(Sheet sheet, Map<String, Object> data, CellStyle headerStyle) {
        int rowNum = 0;

        Row headerRow = sheet.createRow(rowNum++);
        createHeaderCell(headerRow, 0, "指标", headerStyle);
        createHeaderCell(headerRow, 1, "数值", headerStyle);
        createHeaderCell(headerRow, 2, "单位", headerStyle);

        addRow(sheet, rowNum++, "总用电量", data.get("totalEnergy"), "kWh");
        addRow(sheet, rowNum++, "峰值功率", data.get("peakPower"), "kW");
        addRow(sheet, rowNum++, "平均功率", data.get("avgPower"), "kW");
        addRow(sheet, rowNum++, "最小功率", data.get("minPower"), "kW");
        addRow(sheet, rowNum++, "负载率", data.get("loadFactor"), "%");

        for (int i = 0; i < 3; i++)
            sheet.autoSizeColumn(i);
    }

    private void createEconomicSheet(Sheet sheet, Map<String, Object> data, CellStyle headerStyle) {
        int rowNum = 0;

        Row headerRow = sheet.createRow(rowNum++);
        createHeaderCell(headerRow, 0, "指标", headerStyle);
        createHeaderCell(headerRow, 1, "数值", headerStyle);
        createHeaderCell(headerRow, 2, "单位", headerStyle);

        addRow(sheet, rowNum++, "购电成本", data.get("importCost"), "元");
        addRow(sheet, rowNum++, "售电收入", data.get("exportRevenue"), "元");
        addRow(sheet, rowNum++, "自发自用节省", data.get("selfConsumeSaving"), "元");
        addRow(sheet, rowNum++, "总经济效益", data.get("totalBenefit"), "元");
        addRow(sheet, rowNum++, "自给率", data.get("selfSufficiencyRate"), "%");
        addRow(sheet, rowNum++, "平均电价", data.get("avgElectricityPrice"), "元/kWh");

        for (int i = 0; i < 3; i++)
            sheet.autoSizeColumn(i);
    }

    private void createEfficiencySheet(Sheet sheet, Map<String, Object> data, CellStyle headerStyle) {
        int rowNum = 0;

        Row headerRow = sheet.createRow(rowNum++);
        createHeaderCell(headerRow, 0, "指标", headerStyle);
        createHeaderCell(headerRow, 1, "数值", headerStyle);
        createHeaderCell(headerRow, 2, "单位", headerStyle);

        addRow(sheet, rowNum++, "能源利用率", data.get("energyUtilization"), "%");
        addRow(sheet, rowNum++, "可再生能源渗透率", data.get("renewablePenetration"), "%");
        addRow(sheet, rowNum++, "储能利用率", data.get("batteryUtilization"), "%");
        addRow(sheet, rowNum++, "光伏容量因子", data.get("pvCapacityFactor"), "%");
        addRow(sheet, rowNum++, "风电容量因子", data.get("windCapacityFactor"), "%");

        for (int i = 0; i < 3; i++)
            sheet.autoSizeColumn(i);
    }

    private void createHeaderCell(Row row, int col, String value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private void addRow(Sheet sheet, int rowNum, String label, Object value) {
        Row row = sheet.createRow(rowNum);
        row.createCell(0).setCellValue(label);
        row.createCell(1).setCellValue(value != null ? value.toString() : "");
    }

    private void addRow(Sheet sheet, int rowNum, String label, Object value, String unit) {
        Row row = sheet.createRow(rowNum);
        row.createCell(0).setCellValue(label);
        if (value instanceof Number) {
            row.createCell(1).setCellValue(((Number) value).doubleValue());
        } else {
            row.createCell(1).setCellValue(value != null ? value.toString() : "");
        }
        row.createCell(2).setCellValue(unit);
    }

    private double getElectricityPrice(int hour) {
        int[] peakHours = { 9, 10, 11, 14, 15, 16, 17, 18 };
        int[] valleyHours = { 0, 1, 2, 3, 4, 5, 6, 23 };
        for (int h : peakHours)
            if (h == hour)
                return PEAK_PRICE;
        for (int h : valleyHours)
            if (h == hour)
                return VALLEY_PRICE;
        return NORMAL_PRICE;
    }

    private double round(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
