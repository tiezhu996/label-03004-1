package com.microgrid.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.microgrid.entity.*;
import com.microgrid.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final PvService pvService;
    private final WindService windService;
    private final BatteryService batteryService;
    private final LoadService loadService;
    private final GridService gridService;
    private final AlarmService alarmService;
    
    // 数据Mapper用于查询历史数据
    private final PvDataMapper pvDataMapper;
    private final WindDataMapper windDataMapper;
    private final BatteryDataMapper batteryDataMapper;
    private final LoadDataMapper loadDataMapper;
    private final GridStatusMapper gridStatusMapper;

    public Map<String, Object> getOverview() {
        Map<String, Object> overview = new HashMap<>();
        
        // 发电数据
        BigDecimal pvPower = pvService.getTotalPower();
        BigDecimal windPower = windService.getTotalPower();
        BigDecimal totalGeneration = pvPower.add(windPower);
        overview.put("pvPower", pvPower);
        overview.put("windPower", windPower);
        overview.put("totalGeneration", totalGeneration);
        
        // 储能数据
        BigDecimal batteryPower = batteryService.getTotalPower();
        overview.put("batteryPower", batteryPower);
        
        // 负载数据
        BigDecimal loadPower = loadService.getTotalPower();
        overview.put("loadPower", loadPower);
        
        // 电网数据
        Map<String, Object> gridStatus = gridService.getStatus();
        overview.put("gridMode", gridStatus.get("mode"));
        overview.put("gridPower", gridStatus.get("gridPower"));
        overview.put("voltage", gridStatus.get("voltage"));
        overview.put("frequency", gridStatus.get("frequency"));
        overview.put("systemStable", gridStatus.get("systemStable"));
        
        // 自给率计算
        if (loadPower.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal selfSufficiency = totalGeneration.divide(loadPower, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100)).min(BigDecimal.valueOf(100));
            overview.put("selfSufficiency", selfSufficiency.setScale(1, RoundingMode.HALF_UP));
        } else {
            overview.put("selfSufficiency", BigDecimal.valueOf(100));
        }
        
        // 告警统计
        overview.put("alarmStats", alarmService.getStatistics());
        
        return overview;
    }

    public Map<String, Object> getTopology() {
        Map<String, Object> topology = new HashMap<>();
        
        // 光伏节点
        List<Map<String, Object>> pvNodes = pvService.getRealtimeData();
        topology.put("pvSystems", pvNodes);
        
        // 风电节点
        List<Map<String, Object>> windNodes = windService.getRealtimeData();
        topology.put("windSystems", windNodes);
        
        // 储能节点
        List<Map<String, Object>> batteryNodes = batteryService.getRealtimeData();
        topology.put("batterySystems", batteryNodes);
        
        // 负载节点
        List<Map<String, Object>> loadNodes = loadService.getRealtimeData();
        topology.put("loads", loadNodes);
        
        // 电网节点
        Map<String, Object> gridNode = gridService.getStatus();
        topology.put("grid", gridNode);
        
        // 功率平衡
        topology.put("balance", gridService.getBalance());
        
        return topology;
    }

    public Map<String, Object> getTrends(String type, int hours) {
        Map<String, Object> trends = new HashMap<>();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = now.minusHours(hours);
        
        List<Map<String, Object>> data = new ArrayList<>();
        
        switch (type) {
            case "generation":
                data = getGenerationTrends(start, now);
                break;
            case "load":
                data = getLoadTrends(start, now);
                break;
            case "battery":
                data = getBatteryTrends(start, now);
                break;
            case "grid":
                data = getGridTrends(start, now);
                break;
            default:
                data = getOverviewTrends(start, now);
        }
        
        // 如果数据库中没有足够的历史数据，使用模拟数据补充
        if (data.isEmpty()) {
            data = generateSimulatedTrends(type, hours, now);
        }
        
        trends.put("type", type);
        trends.put("data", data);
        trends.put("dataSource", data.isEmpty() ? "simulated" : "database");
        return trends;
    }

    /**
     * 从数据库获取发电趋势数据
     */
    private List<Map<String, Object>> getGenerationTrends(LocalDateTime start, LocalDateTime end) {
        // 查询光伏数据
        List<PvData> pvDataList = pvDataMapper.selectList(
            new LambdaQueryWrapper<PvData>()
                .ge(PvData::getRecordTime, start)
                .le(PvData::getRecordTime, end)
                .orderByAsc(PvData::getRecordTime)
        );
        
        // 查询风电数据
        List<WindData> windDataList = windDataMapper.selectList(
            new LambdaQueryWrapper<WindData>()
                .ge(WindData::getRecordTime, start)
                .le(WindData::getRecordTime, end)
                .orderByAsc(WindData::getRecordTime)
        );
        
        if (pvDataList.isEmpty() && windDataList.isEmpty()) {
            return Collections.emptyList();
        }
        
        // 按5分钟间隔聚合数据（使用平均值，因为同一时间段可能有多个设备的数据）
        Map<String, BigDecimal> pvByInterval = aggregateByIntervalAvg(pvDataList, PvData::getRecordTime, PvData::getPower);
        Map<String, BigDecimal> windByInterval = aggregateByIntervalAvg(windDataList, WindData::getRecordTime, WindData::getPower);
        
        Set<String> allIntervals = new TreeSet<>();
        allIntervals.addAll(pvByInterval.keySet());
        allIntervals.addAll(windByInterval.keySet());
        
        List<Map<String, Object>> result = new ArrayList<>();
        for (String interval : allIntervals) {
            Map<String, Object> point = new HashMap<>();
            point.put("time", interval);
            point.put("pv", pvByInterval.getOrDefault(interval, BigDecimal.ZERO));
            point.put("wind", windByInterval.getOrDefault(interval, BigDecimal.ZERO));
            result.add(point);
        }
        return result;
    }

    /**
     * 从数据库获取负载趋势数据
     */
    private List<Map<String, Object>> getLoadTrends(LocalDateTime start, LocalDateTime end) {
        List<LoadData> loadDataList = loadDataMapper.selectList(
            new LambdaQueryWrapper<LoadData>()
                .ge(LoadData::getRecordTime, start)
                .le(LoadData::getRecordTime, end)
                .orderByAsc(LoadData::getRecordTime)
        );
        
        if (loadDataList.isEmpty()) {
            return Collections.emptyList();
        }
        
        // 按时间间隔聚合总负载
        Map<String, BigDecimal> totalByInterval = aggregateByIntervalAvg(loadDataList, LoadData::getRecordTime, LoadData::getPower);
        
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> entry : new TreeMap<>(totalByInterval).entrySet()) {
            Map<String, Object> point = new HashMap<>();
            point.put("time", entry.getKey());
            point.put("total", entry.getValue());
            // 简化处理：按比例估算生产和办公负载
            BigDecimal total = entry.getValue();
            point.put("production", total.multiply(BigDecimal.valueOf(0.7)).setScale(2, RoundingMode.HALF_UP));
            point.put("office", total.multiply(BigDecimal.valueOf(0.3)).setScale(2, RoundingMode.HALF_UP));
            result.add(point);
        }
        return result;
    }

    /**
     * 从数据库获取储能趋势数据
     */
    private List<Map<String, Object>> getBatteryTrends(LocalDateTime start, LocalDateTime end) {
        List<BatteryData> batteryDataList = batteryDataMapper.selectList(
            new LambdaQueryWrapper<BatteryData>()
                .ge(BatteryData::getRecordTime, start)
                .le(BatteryData::getRecordTime, end)
                .orderByAsc(BatteryData::getRecordTime)
        );
        
        if (batteryDataList.isEmpty()) {
            return Collections.emptyList();
        }
        
        Map<String, BigDecimal> socByInterval = aggregateByIntervalAvg(batteryDataList, BatteryData::getRecordTime, BatteryData::getSoc);
        Map<String, BigDecimal> powerByInterval = aggregateByIntervalAvg(batteryDataList, BatteryData::getRecordTime, BatteryData::getPower);
        
        List<Map<String, Object>> result = new ArrayList<>();
        for (String interval : new TreeSet<>(socByInterval.keySet())) {
            Map<String, Object> point = new HashMap<>();
            point.put("time", interval);
            point.put("soc", socByInterval.get(interval).multiply(BigDecimal.valueOf(100)).setScale(1, RoundingMode.HALF_UP));
            point.put("power", powerByInterval.getOrDefault(interval, BigDecimal.ZERO));
            result.add(point);
        }
        return result;
    }

    /**
     * 从数据库获取电网趋势数据
     */
    private List<Map<String, Object>> getGridTrends(LocalDateTime start, LocalDateTime end) {
        List<GridStatus> gridStatusList = gridStatusMapper.selectList(
            new LambdaQueryWrapper<GridStatus>()
                .ge(GridStatus::getRecordTime, start)
                .le(GridStatus::getRecordTime, end)
                .orderByAsc(GridStatus::getRecordTime)
        );
        
        if (gridStatusList.isEmpty()) {
            return Collections.emptyList();
        }
        
        Map<String, BigDecimal> exchangeByInterval = aggregateByIntervalAvg(gridStatusList, GridStatus::getRecordTime, GridStatus::getGridPower);
        Map<String, BigDecimal> voltageByInterval = aggregateByIntervalAvg(gridStatusList, GridStatus::getRecordTime, GridStatus::getVoltage);
        Map<String, BigDecimal> frequencyByInterval = aggregateByIntervalAvg(gridStatusList, GridStatus::getRecordTime, GridStatus::getFrequency);
        
        List<Map<String, Object>> result = new ArrayList<>();
        for (String interval : new TreeSet<>(exchangeByInterval.keySet())) {
            Map<String, Object> point = new HashMap<>();
            point.put("time", interval);
            point.put("exchange", exchangeByInterval.get(interval));
            point.put("voltage", voltageByInterval.getOrDefault(interval, BigDecimal.valueOf(380)));
            point.put("frequency", frequencyByInterval.getOrDefault(interval, BigDecimal.valueOf(50)));
            result.add(point);
        }
        return result;
    }

    /**
     * 获取综合趋势数据
     */
    private List<Map<String, Object>> getOverviewTrends(LocalDateTime start, LocalDateTime end) {
        List<Map<String, Object>> genData = getGenerationTrends(start, end);
        List<Map<String, Object>> loadData = getLoadTrends(start, end);
        
        if (genData.isEmpty() && loadData.isEmpty()) {
            return Collections.emptyList();
        }
        
        Map<String, Map<String, Object>> merged = new TreeMap<>();
        for (Map<String, Object> point : genData) {
            String time = (String) point.get("time");
            merged.computeIfAbsent(time, k -> new HashMap<>()).putAll(point);
        }
        for (Map<String, Object> point : loadData) {
            String time = (String) point.get("time");
            Map<String, Object> existing = merged.computeIfAbsent(time, k -> new HashMap<>());
            existing.put("load", point.get("total"));
        }
        
        return new ArrayList<>(merged.values());
    }

    /**
     * 按5分钟间隔聚合数据（求和）- 提供更细粒度的趋势数据
     */
    private <T> Map<String, BigDecimal> aggregateByInterval(List<T> dataList, 
            java.util.function.Function<T, LocalDateTime> timeGetter,
            java.util.function.Function<T, BigDecimal> valueGetter) {
        return dataList.stream()
            .filter(d -> valueGetter.apply(d) != null)
            .collect(Collectors.groupingBy(
                d -> {
                    LocalDateTime time = timeGetter.apply(d);
                    int minute = (time.getMinute() / 5) * 5; // 按5分钟取整
                    return time.withMinute(minute).withSecond(0).withNano(0).toString();
                },
                Collectors.reducing(BigDecimal.ZERO, valueGetter, BigDecimal::add)
            ));
    }

    /**
     * 按5分钟间隔聚合数据（求平均）
     */
    private <T> Map<String, BigDecimal> aggregateByIntervalAvg(List<T> dataList,
            java.util.function.Function<T, LocalDateTime> timeGetter,
            java.util.function.Function<T, BigDecimal> valueGetter) {
        Map<String, List<BigDecimal>> grouped = dataList.stream()
            .filter(d -> valueGetter.apply(d) != null)
            .collect(Collectors.groupingBy(
                d -> {
                    LocalDateTime time = timeGetter.apply(d);
                    int minute = (time.getMinute() / 5) * 5;
                    return time.withMinute(minute).withSecond(0).withNano(0).toString();
                },
                Collectors.mapping(valueGetter, Collectors.toList())
            ));
        
        Map<String, BigDecimal> result = new HashMap<>();
        for (Map.Entry<String, List<BigDecimal>> entry : grouped.entrySet()) {
            List<BigDecimal> values = entry.getValue();
            BigDecimal sum = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            result.put(entry.getKey(), sum.divide(BigDecimal.valueOf(values.size()), 2, RoundingMode.HALF_UP));
        }
        return result;
    }

    /**
     * 生成模拟趋势数据（当数据库无数据时使用）- 按5分钟间隔
     */
    private List<Map<String, Object>> generateSimulatedTrends(String type, int hours, LocalDateTime now) {
        List<Map<String, Object>> data = new ArrayList<>();
        int intervals = hours * 12; // 每小时12个5分钟间隔
        for (int i = intervals; i >= 0; i--) {
            LocalDateTime time = now.minusMinutes(i * 5);
            Map<String, Object> point = new HashMap<>();
            int minute = (time.getMinute() / 5) * 5;
            point.put("time", time.withMinute(minute).withSecond(0).withNano(0).toString());
            
            int hour = time.getHour();
            double pvFactor = calculatePvFactor(hour);
            double windFactor = 0.3 + Math.random() * 0.5;
            double loadFactor = calculateLoadFactor(hour);
            
            switch (type) {
                case "generation":
                    point.put("pv", BigDecimal.valueOf(1000 * pvFactor).setScale(2, RoundingMode.HALF_UP));
                    point.put("wind", BigDecimal.valueOf(1400 * windFactor).setScale(2, RoundingMode.HALF_UP));
                    break;
                case "load":
                    BigDecimal total = BigDecimal.valueOf(1500 * loadFactor).setScale(2, RoundingMode.HALF_UP);
                    point.put("total", total);
                    point.put("production", total.multiply(BigDecimal.valueOf(0.7)).setScale(2, RoundingMode.HALF_UP));
                    point.put("office", total.multiply(BigDecimal.valueOf(0.3)).setScale(2, RoundingMode.HALF_UP));
                    break;
                case "battery":
                    point.put("soc", BigDecimal.valueOf(50 + Math.sin(i * 0.1) * 30).setScale(1, RoundingMode.HALF_UP));
                    point.put("power", BigDecimal.valueOf(Math.cos(i * 0.1) * 200).setScale(2, RoundingMode.HALF_UP));
                    break;
                case "grid":
                    double gen = 1000 * pvFactor + 1400 * windFactor;
                    double load = 1500 * loadFactor;
                    point.put("exchange", BigDecimal.valueOf(load - gen).setScale(2, RoundingMode.HALF_UP));
                    point.put("voltage", BigDecimal.valueOf(380 + Math.random() * 4 - 2).setScale(2, RoundingMode.HALF_UP));
                    point.put("frequency", BigDecimal.valueOf(50 + Math.random() * 0.1 - 0.05).setScale(2, RoundingMode.HALF_UP));
                    break;
                default:
                    point.put("pv", BigDecimal.valueOf(1000 * pvFactor).setScale(2, RoundingMode.HALF_UP));
                    point.put("wind", BigDecimal.valueOf(1400 * windFactor).setScale(2, RoundingMode.HALF_UP));
                    point.put("load", BigDecimal.valueOf(1500 * loadFactor).setScale(2, RoundingMode.HALF_UP));
            }
            data.add(point);
        }
        return data;
    }

    private double calculatePvFactor(int hour) {
        if (hour < 6 || hour > 18) return 0;
        return Math.exp(-Math.pow(hour - 12, 2) / 18.0);
    }

    private double calculateLoadFactor(int hour) {
        // 工业园区负载曲线
        if (hour >= 8 && hour <= 17) {
            return 0.8 + Math.random() * 0.2; // 工作时间高负载
        } else if (hour >= 18 && hour <= 22) {
            return 0.5 + Math.random() * 0.2; // 晚间中等负载
        } else {
            return 0.2 + Math.random() * 0.1; // 夜间低负载
        }
    }
}
