package com.microgrid.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.microgrid.common.BusinessException;
import com.microgrid.dto.WindSystemDTO;
import com.microgrid.entity.WindData;
import com.microgrid.entity.WindSystem;
import com.microgrid.mapper.WindDataMapper;
import com.microgrid.mapper.WindSystemMapper;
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
public class WindService {

    private final WindSystemMapper windSystemMapper;
    private final WindDataMapper windDataMapper;
    private final ElectricalSimulationService electricalSimService;

    public List<WindSystem> listSystems() {
        return windSystemMapper.selectList(new LambdaQueryWrapper<WindSystem>().orderByAsc(WindSystem::getId));
    }

    public WindSystem getSystem(Long id) {
        WindSystem system = windSystemMapper.selectById(id);
        if (system == null) {
            throw new BusinessException("风电系统不存在");
        }
        return system;
    }

    public void createSystem(WindSystemDTO dto) {
        WindSystem system = new WindSystem();
        system.setName(dto.getName());
        system.setCapacity(dto.getCapacity());
        system.setCutInSpeed(dto.getCutInSpeed());
        system.setRatedSpeed(dto.getRatedSpeed());
        system.setCutOutSpeed(dto.getCutOutSpeed());
        system.setHubHeight(dto.getHubHeight());
        system.setRotorDiameter(dto.getRotorDiameter());
        system.setStatus("RUNNING");
        system.setCreateTime(LocalDateTime.now());
        windSystemMapper.insert(system);
        log.info("创建风电系统: {}", dto.getName());
    }

    public void updateSystem(Long id, WindSystemDTO dto) {
        WindSystem system = getSystem(id);
        system.setName(dto.getName());
        system.setCapacity(dto.getCapacity());
        system.setCutInSpeed(dto.getCutInSpeed());
        system.setRatedSpeed(dto.getRatedSpeed());
        system.setCutOutSpeed(dto.getCutOutSpeed());
        system.setStatus(dto.getStatus());
        windSystemMapper.updateById(system);
        log.info("更新风电系统: {}", system.getName());
    }

    public List<Map<String, Object>> getRealtimeData() {
        List<WindSystem> systems = listSystems();
        List<Map<String, Object>> result = new ArrayList<>();
        for (WindSystem system : systems) {
            Map<String, Object> data = new HashMap<>();
            data.put("id", system.getId());
            data.put("name", system.getName());
            data.put("capacity", system.getCapacity());
            data.put("status", system.getStatus());
            // 模拟实时数据
            WindData simData = simulateWindData(system);
            data.put("power", simData.getPower());
            data.put("windSpeed", simData.getWindSpeed());
            data.put("windDirection", simData.getWindDirection());
            data.put("rpm", simData.getRpm());
            data.put("voltage", simData.getVoltage());
            data.put("current", simData.getCurrentVal());
            result.add(data);
        }
        return result;
    }

    public List<WindData> getHistoryData(Long windId, LocalDateTime start, LocalDateTime end) {
        return windDataMapper.selectList(
            new LambdaQueryWrapper<WindData>()
                .eq(WindData::getWindId, windId)
                .ge(WindData::getRecordTime, start)
                .le(WindData::getRecordTime, end)
                .orderByAsc(WindData::getRecordTime)
        );
    }

    public WindData simulateWindData(WindSystem system) {
        // 模拟风速（3-15 m/s随机波动）
        double windSpeed = 5 + Math.random() * 10;
        double windDirection = Math.random() * 360;
        
        double cutIn = system.getCutInSpeed().doubleValue();
        double rated = system.getRatedSpeed().doubleValue();
        double cutOut = system.getCutOutSpeed().doubleValue();
        double capacity = system.getCapacity().doubleValue();
        
        double power = 0;
        double rpm = 0;
        
        if (!"RUNNING".equals(system.getStatus())) {
            power = 0;
            rpm = 0;
        } else if (windSpeed < cutIn || windSpeed > cutOut) {
            power = 0;
            rpm = 0;
        } else if (windSpeed >= rated) {
            power = capacity;
            rpm = 15 + Math.random() * 2;
        } else {
            // 立方关系
            double ratio = Math.pow((windSpeed - cutIn) / (rated - cutIn), 3);
            power = capacity * ratio;
            rpm = 8 + ratio * 7 + Math.random() * 2;
        }
        
        // 使用统一电气仿真服务计算电压电流
        Map<String, BigDecimal> elecParams = electricalSimService.getWindElectricalParams(power, system.getId());
        
        WindData data = new WindData();
        data.setWindId(system.getId());
        data.setPower(BigDecimal.valueOf(power).setScale(2, RoundingMode.HALF_UP));
        data.setWindSpeed(BigDecimal.valueOf(windSpeed).setScale(2, RoundingMode.HALF_UP));
        data.setWindDirection(BigDecimal.valueOf(windDirection).setScale(2, RoundingMode.HALF_UP));
        data.setRpm(BigDecimal.valueOf(rpm).setScale(2, RoundingMode.HALF_UP));
        data.setVoltage(elecParams.get("voltage"));
        data.setCurrentVal(elecParams.get("current"));
        data.setRecordTime(LocalDateTime.now());
        return data;
    }

    public BigDecimal getTotalPower() {
        List<Map<String, Object>> data = getRealtimeData();
        return data.stream()
            .map(d -> (BigDecimal) d.get("power"))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
