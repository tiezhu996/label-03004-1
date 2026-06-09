package com.microgrid.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 电上网管理服务
 * 实现详细的余电上网管理功能：
 * 1. 上网功率限制配置
 * 2. 分时电价配置
 * 3. 上网收益统计
 * 4. 电力交易记录
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GridExportService {

    private final GridService gridService;

    // 上网配置
    private boolean exportEnabled = true;
    private double maxExportPower = 1000.0; // 最大上网功率限制 (kW)
    private double minExportPower = 10.0;   // 最小上网功率阈值 (kW)

    // 电价配置 (元/kWh)
    private Map<String, Double> importPrices = new ConcurrentHashMap<>(Map.of(
        "PEAK", 1.20,
        "NORMAL", 0.80,
        "VALLEY", 0.40
    ));

    private Map<String, Double> exportPrices = new ConcurrentHashMap<>(Map.of(
        "PV", 0.35,      // 光伏上网电价
        "WIND", 0.38,    // 风电上网电价
        "STORAGE", 0.50  // 储能调峰补贴
    ));

    // 峰谷时段配置
    private List<Integer> peakHours = new ArrayList<>(Arrays.asList(9, 10, 11, 14, 15, 16, 17, 18));
    private List<Integer> valleyHours = new ArrayList<>(Arrays.asList(0, 1, 2, 3, 4, 5, 6, 23));

    // 累计统计数据
    private double totalExportEnergy = 0;      // 累计上网电量 (kWh)
    private double totalImportEnergy = 0;      // 累计购电电量 (kWh)
    private double totalExportRevenue = 0;     // 累计上网收益 (元)
    private double totalImportCost = 0;        // 累计购电成本 (元)
    private LocalDateTime lastUpdateTime = LocalDateTime.now();

    // 交易记录
    private final List<Map<String, Object>> transactionRecords = Collections.synchronizedList(new ArrayList<>());
    private static final int MAX_RECORDS = 1000;

    /**
     * 获取电上网配置
     */
    public Map<String, Object> getExportConfig() {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("exportEnabled", exportEnabled);
        config.put("maxExportPower", maxExportPower);
        config.put("minExportPower", minExportPower);
        config.put("importPrices", new LinkedHashMap<>(importPrices));
        config.put("exportPrices", new LinkedHashMap<>(exportPrices));
        config.put("peakHours", new ArrayList<>(peakHours));
        config.put("valleyHours", new ArrayList<>(valleyHours));
        return config;
    }

    /**
     * 更新电上网配置
     */
    public void updateExportConfig(Map<String, Object> config) {
        if (config.containsKey("exportEnabled")) {
            this.exportEnabled = (Boolean) config.get("exportEnabled");
            gridService.setExportEnabled(this.exportEnabled);
        }
        if (config.containsKey("maxExportPower")) {
            this.maxExportPower = ((Number) config.get("maxExportPower")).doubleValue();
        }
        if (config.containsKey("minExportPower")) {
            this.minExportPower = ((Number) config.get("minExportPower")).doubleValue();
        }
        if (config.containsKey("importPrices")) {
            Map<String, Object> prices = (Map<String, Object>) config.get("importPrices");
            prices.forEach((k, v) -> importPrices.put(k, ((Number) v).doubleValue()));
        }
        if (config.containsKey("exportPrices")) {
            Map<String, Object> prices = (Map<String, Object>) config.get("exportPrices");
            prices.forEach((k, v) -> exportPrices.put(k, ((Number) v).doubleValue()));
        }
        if (config.containsKey("peakHours")) {
            this.peakHours = new ArrayList<>((List<Integer>) config.get("peakHours"));
        }
        if (config.containsKey("valleyHours")) {
            this.valleyHours = new ArrayList<>((List<Integer>) config.get("valleyHours"));
        }
        log.info("电上网配置已更新: {}", config);
    }

    /**
     * 获取当前电价
     */
    public Map<String, Object> getCurrentPrices() {
        int currentHour = LocalTime.now().getHour();
        String period = getPricePeriod(currentHour);
        
        Map<String, Object> prices = new LinkedHashMap<>();
        prices.put("currentHour", currentHour);
        prices.put("period", period);
        prices.put("periodName", getPeriodName(period));
        prices.put("importPrice", importPrices.get(period));
        prices.put("exportPricePv", exportPrices.get("PV"));
        prices.put("exportPriceWind", exportPrices.get("WIND"));
        prices.put("exportPriceStorage", exportPrices.get("STORAGE"));
        return prices;
    }

    /**
     * 获取电价时段
     */
    public String getPricePeriod(int hour) {
        if (peakHours.contains(hour)) {
            return "PEAK";
        } else if (valleyHours.contains(hour)) {
            return "VALLEY";
        }
        return "NORMAL";
    }

    private String getPeriodName(String period) {
        switch (period) {
            case "PEAK": return "峰时";
            case "VALLEY": return "谷时";
            default: return "平时";
        }
    }

    /**
     * 计算实际上网功率（考虑限制）
     */
    public double calculateActualExportPower(double availablePower) {
        if (!exportEnabled) {
            return 0;
        }
        if (availablePower < minExportPower) {
            return 0; // 低于最小阈值不上网
        }
        return Math.min(availablePower, maxExportPower);
    }

    /**
     * 记录电力交易
     */
    public void recordTransaction(String type, double power, double energy, double price, double amount) {
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("time", LocalDateTime.now());
        record.put("type", type); // EXPORT or IMPORT
        record.put("power", BigDecimal.valueOf(power).setScale(2, RoundingMode.HALF_UP));
        record.put("energy", BigDecimal.valueOf(energy).setScale(4, RoundingMode.HALF_UP));
        record.put("price", BigDecimal.valueOf(price).setScale(4, RoundingMode.HALF_UP));
        record.put("amount", BigDecimal.valueOf(amount).setScale(4, RoundingMode.HALF_UP));
        record.put("period", getPricePeriod(LocalTime.now().getHour()));

        synchronized (transactionRecords) {
            transactionRecords.add(record);
            // 保持记录数量限制
            while (transactionRecords.size() > MAX_RECORDS) {
                transactionRecords.remove(0);
            }
        }

        // 更新累计统计
        if ("EXPORT".equals(type)) {
            totalExportEnergy += energy;
            totalExportRevenue += amount;
        } else {
            totalImportEnergy += energy;
            totalImportCost += amount;
        }
        lastUpdateTime = LocalDateTime.now();
    }

    /**
     * 处理电力交换（每个控制周期调用）
     */
    public Map<String, Object> processGridExchange(double netPower, double pvPower, double windPower) {
        Map<String, Object> result = new LinkedHashMap<>();
        int currentHour = LocalTime.now().getHour();
        String period = getPricePeriod(currentHour);
        double deltaTime = 5.0 / 3600; // 5秒转换为小时

        if (netPower > 0) {
            // 功率过剩，可以上网
            double actualExport = calculateActualExportPower(netPower);
            if (actualExport > 0) {
                // 计算上网电价（按发电来源加权）
                double totalGen = pvPower + windPower;
                double weightedPrice = 0;
                if (totalGen > 0) {
                    weightedPrice = (pvPower * exportPrices.get("PV") + windPower * exportPrices.get("WIND")) / totalGen;
                } else {
                    weightedPrice = exportPrices.get("STORAGE"); // 储能放电上网
                }

                double energy = actualExport * deltaTime;
                double revenue = energy * weightedPrice;
                recordTransaction("EXPORT", actualExport, energy, weightedPrice, revenue);

                result.put("action", "EXPORT");
                result.put("power", actualExport);
                result.put("energy", energy);
                result.put("price", weightedPrice);
                result.put("revenue", revenue);
                result.put("curtailed", netPower - actualExport); // 弃电量
            } else {
                result.put("action", "CURTAIL");
                result.put("curtailed", netPower);
            }
        } else if (netPower < 0) {
            // 功率不足，需要购电
            double importPower = Math.abs(netPower);
            double importPrice = importPrices.get(period);
            double energy = importPower * deltaTime;
            double cost = energy * importPrice;
            recordTransaction("IMPORT", importPower, energy, importPrice, cost);

            result.put("action", "IMPORT");
            result.put("power", importPower);
            result.put("energy", energy);
            result.put("price", importPrice);
            result.put("cost", cost);
        } else {
            result.put("action", "BALANCED");
        }

        result.put("period", period);
        result.put("periodName", getPeriodName(period));
        return result;
    }

    /**
     * 获取收益统计
     */
    public Map<String, Object> getRevenueStatistics() {
        Map<String, Object> stats = new LinkedHashMap<>();
        
        // 累计统计
        stats.put("totalExportEnergy", BigDecimal.valueOf(totalExportEnergy).setScale(2, RoundingMode.HALF_UP));
        stats.put("totalImportEnergy", BigDecimal.valueOf(totalImportEnergy).setScale(2, RoundingMode.HALF_UP));
        stats.put("totalExportRevenue", BigDecimal.valueOf(totalExportRevenue).setScale(2, RoundingMode.HALF_UP));
        stats.put("totalImportCost", BigDecimal.valueOf(totalImportCost).setScale(2, RoundingMode.HALF_UP));
        stats.put("netRevenue", BigDecimal.valueOf(totalExportRevenue - totalImportCost).setScale(2, RoundingMode.HALF_UP));
        stats.put("lastUpdateTime", lastUpdateTime);

        // 计算各时段统计
        Map<String, Double> periodExport = new LinkedHashMap<>();
        Map<String, Double> periodImport = new LinkedHashMap<>();
        Map<String, Double> periodRevenue = new LinkedHashMap<>();
        Map<String, Double> periodCost = new LinkedHashMap<>();

        synchronized (transactionRecords) {
            for (Map<String, Object> record : transactionRecords) {
                String period = (String) record.get("period");
                String type = (String) record.get("type");
                double energy = ((BigDecimal) record.get("energy")).doubleValue();
                double amount = ((BigDecimal) record.get("amount")).doubleValue();

                if ("EXPORT".equals(type)) {
                    periodExport.merge(period, energy, Double::sum);
                    periodRevenue.merge(period, amount, Double::sum);
                } else {
                    periodImport.merge(period, energy, Double::sum);
                    periodCost.merge(period, amount, Double::sum);
                }
            }
        }

        stats.put("periodExport", periodExport);
        stats.put("periodImport", periodImport);
        stats.put("periodRevenue", periodRevenue);
        stats.put("periodCost", periodCost);

        // 计算峰谷套利收益
        double peakDischargeRevenue = periodRevenue.getOrDefault("PEAK", 0.0);
        double valleyChargeCost = periodCost.getOrDefault("VALLEY", 0.0);
        double arbitrageProfit = peakDischargeRevenue - valleyChargeCost;
        stats.put("arbitrageProfit", BigDecimal.valueOf(arbitrageProfit).setScale(2, RoundingMode.HALF_UP));

        return stats;
    }

    /**
     * 获取最近交易记录
     */
    public List<Map<String, Object>> getRecentTransactions(int limit) {
        synchronized (transactionRecords) {
            int start = Math.max(0, transactionRecords.size() - limit);
            return new ArrayList<>(transactionRecords.subList(start, transactionRecords.size()));
        }
    }

    /**
     * 获取24小时电价曲线
     */
    public List<Map<String, Object>> getPriceCurve() {
        List<Map<String, Object>> curve = new ArrayList<>();
        for (int hour = 0; hour < 24; hour++) {
            Map<String, Object> point = new LinkedHashMap<>();
            String period = getPricePeriod(hour);
            point.put("hour", hour);
            point.put("period", period);
            point.put("periodName", getPeriodName(period));
            point.put("importPrice", importPrices.get(period));
            point.put("exportPricePv", exportPrices.get("PV"));
            point.put("exportPriceWind", exportPrices.get("WIND"));
            curve.add(point);
        }
        return curve;
    }

    /**
     * 重置统计数据
     */
    public void resetStatistics() {
        totalExportEnergy = 0;
        totalImportEnergy = 0;
        totalExportRevenue = 0;
        totalImportCost = 0;
        synchronized (transactionRecords) {
            transactionRecords.clear();
        }
        lastUpdateTime = LocalDateTime.now();
        log.info("电力交易统计数据已重置");
    }

    // Getters
    public boolean isExportEnabled() {
        return exportEnabled;
    }

    public double getMaxExportPower() {
        return maxExportPower;
    }

    public double getImportPrice(String period) {
        return importPrices.getOrDefault(period, 0.8);
    }

    public double getExportPrice(String type) {
        return exportPrices.getOrDefault(type, 0.35);
    }
}
