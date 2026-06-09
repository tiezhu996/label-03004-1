package com.microgrid.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.microgrid.common.BusinessException;
import com.microgrid.dto.PvSystemDTO;
import com.microgrid.entity.PvData;
import com.microgrid.entity.PvSystem;
import com.microgrid.mapper.PvDataMapper;
import com.microgrid.mapper.PvSystemMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PvService {

    private final PvSystemMapper pvSystemMapper;
    private final PvDataMapper pvDataMapper;
    private final ElectricalSimulationService electricalSimService;
    private final PvSimulationModel pvSimulationModel;

    public List<PvSystem> listSystems() {
        return pvSystemMapper.selectList(new LambdaQueryWrapper<PvSystem>().orderByAsc(PvSystem::getId));
    }

    public PvSystem getSystem(Long id) {
        PvSystem system = pvSystemMapper.selectById(id);
        if (system == null) {
            throw new BusinessException("光伏系统不存在");
        }
        return system;
    }

    public void createSystem(PvSystemDTO dto) {
        PvSystem system = new PvSystem();
        system.setName(dto.getName());
        system.setCapacity(dto.getCapacity());
        system.setEfficiency(dto.getEfficiency());
        system.setPanelCount(dto.getPanelCount());
        system.setTiltAngle(dto.getTiltAngle());
        system.setStatus("RUNNING");
        system.setCreateTime(LocalDateTime.now());
        pvSystemMapper.insert(system);
        log.info("创建光伏系统: {}", dto.getName());
    }

    public void updateSystem(Long id, PvSystemDTO dto) {
        PvSystem system = getSystem(id);
        system.setName(dto.getName());
        system.setCapacity(dto.getCapacity());
        system.setEfficiency(dto.getEfficiency());
        system.setPanelCount(dto.getPanelCount());
        system.setTiltAngle(dto.getTiltAngle());
        system.setStatus(dto.getStatus());
        pvSystemMapper.updateById(system);
        log.info("更新光伏系统: {}", system.getName());
    }

    public List<Map<String, Object>> getRealtimeData() {
        List<PvSystem> systems = listSystems();
        List<Map<String, Object>> result = new ArrayList<>();
        for (PvSystem system : systems) {
            Map<String, Object> data = new HashMap<>();
            data.put("id", system.getId());
            data.put("name", system.getName());
            data.put("capacity", system.getCapacity());
            data.put("status", system.getStatus());
            // 模拟实时数据
            PvData simData = simulatePvData(system);
            data.put("power", simData.getPower());
            data.put("irradiance", simData.getIrradiance());
            data.put("temperature", simData.getTemperature());
            data.put("voltage", simData.getVoltage());
            data.put("current", simData.getCurrentVal());
            data.put("efficiency", system.getEfficiency().multiply(BigDecimal.valueOf(100)));
            result.add(data);
        }
        return result;
    }

    public List<PvData> getHistoryData(Long pvId, LocalDateTime start, LocalDateTime end) {
        return pvDataMapper.selectList(
            new LambdaQueryWrapper<PvData>()
                .eq(PvData::getPvId, pvId)
                .ge(PvData::getRecordTime, start)
                .le(PvData::getRecordTime, end)
                .orderByAsc(PvData::getRecordTime)
        );
    }

    public PvData simulatePvData(PvSystem system) {
        // 使用精细化单二极管模型进行光伏模拟
        PvSimulationModel.PvSimulationResult simResult = pvSimulationModel.simulate(
            system.getCapacity().doubleValue(),
            system.getPanelCount() != null ? system.getPanelCount() : 100,
            system.getTiltAngle() != null ? system.getTiltAngle().doubleValue() : 30.0,
            system.getEfficiency().doubleValue(),
            null,  // 自动计算环境温度
            null   // 自动计算辐照度
        );
        
        double power = simResult.power / 1000.0;  // 转换为kW
        
        if (!"RUNNING".equals(system.getStatus())) {
            power = 0;
        }
        
        // 使用统一电气仿真服务计算电压电流
        Map<String, BigDecimal> elecParams = electricalSimService.getPvElectricalParams(power, system.getId());
        
        PvData data = new PvData();
        data.setPvId(system.getId());
        data.setPower(BigDecimal.valueOf(power).setScale(2, RoundingMode.HALF_UP));
        data.setIrradiance(BigDecimal.valueOf(simResult.irradiance).setScale(2, RoundingMode.HALF_UP));
        data.setTemperature(BigDecimal.valueOf(simResult.cellTemperature).setScale(2, RoundingMode.HALF_UP));
        data.setVoltage(elecParams.get("voltage"));
        data.setCurrentVal(elecParams.get("current"));
        data.setRecordTime(LocalDateTime.now());
        return data;
    }

    /**
     * 获取光伏系统详细模拟参数（供前端展示）
     */
    public Map<String, Object> getDetailedSimulation(Long pvId) {
        PvSystem system = getSystem(pvId);
        PvSimulationModel.PvSimulationResult simResult = pvSimulationModel.simulate(
            system.getCapacity().doubleValue(),
            system.getPanelCount() != null ? system.getPanelCount() : 100,
            system.getTiltAngle() != null ? system.getTiltAngle().doubleValue() : 30.0,
            system.getEfficiency().doubleValue(),
            null, null
        );
        
        Map<String, Object> result = new HashMap<>();
        result.put("power", simResult.power / 1000.0);
        result.put("voltage", simResult.voltage);
        result.put("current", simResult.current);
        result.put("irradiance", simResult.irradiance);
        result.put("cellTemperature", simResult.cellTemperature);
        result.put("ambientTemperature", simResult.ambientTemperature);
        result.put("efficiency", simResult.efficiency * 100);
        result.put("fillFactor", simResult.fillFactor);
        result.put("performanceRatio", simResult.performanceRatio);
        return result;
    }

    public BigDecimal getTotalPower() {
        List<Map<String, Object>> data = getRealtimeData();
        return data.stream()
            .map(d -> (BigDecimal) d.get("power"))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
