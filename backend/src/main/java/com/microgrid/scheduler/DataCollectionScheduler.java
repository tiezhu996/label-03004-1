package com.microgrid.scheduler;

import com.microgrid.entity.*;
import com.microgrid.mapper.*;
import com.microgrid.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 数据采集定时任务
 * 定期采集各子系统运行数据并持久化到数据库
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataCollectionScheduler {

    private final PvService pvService;
    private final WindService windService;
    private final BatteryService batteryService;
    private final LoadService loadService;
    private final GridService gridService;
    
    private final PvDataMapper pvDataMapper;
    private final WindDataMapper windDataMapper;
    private final BatteryDataMapper batteryDataMapper;
    private final LoadDataMapper loadDataMapper;
    private final GridStatusMapper gridStatusMapper;

    /**
     * 每分钟采集一次数据
     */
    @Scheduled(fixedRate = 60000)
    public void collectData() {
        LocalDateTime now = LocalDateTime.now();
        log.debug("开始数据采集: {}", now);
        
        try {
            collectPvData(now);
            collectWindData(now);
            collectBatteryData(now);
            collectLoadData(now);
            collectGridData(now);
            log.debug("数据采集完成: {}", now);
        } catch (Exception e) {
            log.error("数据采集异常", e);
        }
    }

    private void collectPvData(LocalDateTime time) {
        List<PvSystem> systems = pvService.listSystems();
        for (PvSystem system : systems) {
            PvData data = pvService.simulatePvData(system);
            data.setRecordTime(time);
            pvDataMapper.insert(data);
        }
    }

    private void collectWindData(LocalDateTime time) {
        List<WindSystem> systems = windService.listSystems();
        for (WindSystem system : systems) {
            WindData data = windService.simulateWindData(system);
            data.setRecordTime(time);
            windDataMapper.insert(data);
        }
    }

    private void collectBatteryData(LocalDateTime time) {
        List<Map<String, Object>> realtimeData = batteryService.getRealtimeData();
        for (Map<String, Object> data : realtimeData) {
            BatteryData batteryData = new BatteryData();
            batteryData.setBatteryId((Long) data.get("id"));
            batteryData.setSoc(((BigDecimal) data.get("soc")).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
            batteryData.setPower((BigDecimal) data.get("power"));
            batteryData.setVoltage((BigDecimal) data.get("voltage"));
            batteryData.setCurrentVal((BigDecimal) data.get("current"));
            batteryData.setTemperature((BigDecimal) data.get("temperature"));
            batteryData.setMode((String) data.get("mode"));
            batteryData.setRecordTime(time);
            batteryDataMapper.insert(batteryData);
        }
    }

    private void collectLoadData(LocalDateTime time) {
        List<Map<String, Object>> realtimeData = loadService.getRealtimeData();
        for (Map<String, Object> data : realtimeData) {
            LoadData loadData = new LoadData();
            loadData.setLoadId((Long) data.get("id"));
            loadData.setPower((BigDecimal) data.get("power"));
            loadData.setVoltage((BigDecimal) data.get("voltage"));
            loadData.setCurrentVal((BigDecimal) data.get("current"));
            loadData.setPowerFactor((BigDecimal) data.get("powerFactor"));
            loadData.setRecordTime(time);
            loadDataMapper.insert(loadData);
        }
    }

    private void collectGridData(LocalDateTime time) {
        Map<String, Object> status = gridService.getStatus();
        GridStatus gridStatus = new GridStatus();
        gridStatus.setMode((String) status.get("mode"));
        gridStatus.setVoltage((BigDecimal) status.get("voltage"));
        gridStatus.setFrequency((BigDecimal) status.get("frequency"));
        gridStatus.setPhaseAngle(BigDecimal.ZERO);
        gridStatus.setGridPower((BigDecimal) status.get("gridPower"));
        gridStatus.setPccVoltage((BigDecimal) status.get("voltage"));
        gridStatus.setPccCurrent(BigDecimal.ZERO);
        gridStatus.setRecordTime(time);
        gridStatusMapper.insert(gridStatus);
    }
}
