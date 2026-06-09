package com.microgrid.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.microgrid.common.BusinessException;
import com.microgrid.dto.BatterySystemDTO;
import com.microgrid.entity.BatteryData;
import com.microgrid.entity.BatterySystem;
import com.microgrid.mapper.BatteryDataMapper;
import com.microgrid.mapper.BatterySystemMapper;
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
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class BatteryService {

    private final BatterySystemMapper batterySystemMapper;
    private final BatteryDataMapper batteryDataMapper;
    
    // 模拟SOC状态存储
    private final Map<Long, Double> socState = new ConcurrentHashMap<>();
    private final Map<Long, String> modeState = new ConcurrentHashMap<>();
    private final Map<Long, Double> powerState = new ConcurrentHashMap<>();

    public List<BatterySystem> listSystems() {
        return batterySystemMapper.selectList(new LambdaQueryWrapper<BatterySystem>().orderByAsc(BatterySystem::getId));
    }

    public BatterySystem getSystem(Long id) {
        BatterySystem system = batterySystemMapper.selectById(id);
        if (system == null) {
            throw new BusinessException("储能系统不存在");
        }
        return system;
    }

    public void createSystem(BatterySystemDTO dto) {
        BatterySystem system = new BatterySystem();
        system.setName(dto.getName());
        system.setCapacity(dto.getCapacity());
        system.setMaxChargeRate(dto.getMaxChargeRate());
        system.setMaxDischargeRate(dto.getMaxDischargeRate());
        system.setChargeEfficiency(dto.getChargeEfficiency());
        system.setDischargeEfficiency(dto.getDischargeEfficiency());
        system.setSocMin(dto.getSocMin());
        system.setSocMax(dto.getSocMax());
        system.setStatus("STANDBY");
        system.setCreateTime(LocalDateTime.now());
        batterySystemMapper.insert(system);
        socState.put(system.getId(), 0.5);
        log.info("创建储能系统: {}", dto.getName());
    }

    public void updateSystem(Long id, BatterySystemDTO dto) {
        BatterySystem system = getSystem(id);
        system.setName(dto.getName());
        system.setCapacity(dto.getCapacity());
        system.setMaxChargeRate(dto.getMaxChargeRate());
        system.setMaxDischargeRate(dto.getMaxDischargeRate());
        system.setChargeEfficiency(dto.getChargeEfficiency());
        system.setDischargeEfficiency(dto.getDischargeEfficiency());
        system.setSocMin(dto.getSocMin());
        system.setSocMax(dto.getSocMax());
        batterySystemMapper.updateById(system);
        log.info("更新储能系统: {}", system.getName());
    }

    public void charge(Long id, BigDecimal power) {
        BatterySystem system = getSystem(id);
        if (power.compareTo(system.getMaxChargeRate()) > 0) {
            throw new BusinessException("充电功率超过最大限制");
        }
        double currentSoc = socState.getOrDefault(id, 0.5);
        if (currentSoc >= system.getSocMax().doubleValue()) {
            throw new BusinessException("SOC已达上限，无法充电");
        }
        modeState.put(id, "CHARGE");
        powerState.put(id, power.doubleValue());
        
        // 立即更新SOC以提供即时反馈（模拟5分钟的充电效果）
        double efficiency = system.getChargeEfficiency().doubleValue();
        double deltaSoc = (power.doubleValue() * efficiency * (5.0 / 60)) / system.getCapacity().doubleValue();
        double newSoc = Math.min(system.getSocMax().doubleValue(), currentSoc + deltaSoc);
        socState.put(id, newSoc);
        
        system.setStatus("CHARGING");
        batterySystemMapper.updateById(system);
        log.info("储能系统{}开始充电，功率: {}kW, SOC: {:.1f}% -> {:.1f}%", system.getName(), power, currentSoc * 100, newSoc * 100);
    }

    public void discharge(Long id, BigDecimal power) {
        BatterySystem system = getSystem(id);
        if (power.compareTo(system.getMaxDischargeRate()) > 0) {
            throw new BusinessException("放电功率超过最大限制");
        }
        double currentSoc = socState.getOrDefault(id, 0.5);
        if (currentSoc <= system.getSocMin().doubleValue()) {
            throw new BusinessException("SOC已达下限，无法放电");
        }
        modeState.put(id, "DISCHARGE");
        powerState.put(id, -power.doubleValue());
        
        // 立即更新SOC以提供即时反馈（模拟5分钟的放电效果）
        double efficiency = system.getDischargeEfficiency().doubleValue();
        double deltaSoc = (power.doubleValue() * efficiency * (5.0 / 60)) / system.getCapacity().doubleValue();
        double newSoc = Math.max(system.getSocMin().doubleValue(), currentSoc - deltaSoc);
        socState.put(id, newSoc);
        
        system.setStatus("DISCHARGING");
        batterySystemMapper.updateById(system);
        log.info("储能系统{}开始放电，功率: {}kW, SOC: {:.1f}% -> {:.1f}%", system.getName(), power, currentSoc * 100, newSoc * 100);
    }

    public void standby(Long id) {
        BatterySystem system = getSystem(id);
        modeState.put(id, "STANDBY");
        powerState.put(id, 0.0);
        system.setStatus("STANDBY");
        batterySystemMapper.updateById(system);
        log.info("储能系统{}进入待机状态", system.getName());
    }

    public List<Map<String, Object>> getRealtimeData() {
        List<BatterySystem> systems = listSystems();
        List<Map<String, Object>> result = new ArrayList<>();
        for (BatterySystem system : systems) {
            Map<String, Object> data = new HashMap<>();
            data.put("id", system.getId());
            data.put("name", system.getName());
            data.put("capacity", system.getCapacity());
            data.put("status", system.getStatus());
            
            // 获取模拟状态
            double soc = socState.getOrDefault(system.getId(), 0.5);
            String mode = modeState.getOrDefault(system.getId(), "STANDBY");
            double power = powerState.getOrDefault(system.getId(), 0.0);
            
            // 更新SOC（模拟2秒的变化，与前端轮询间隔匹配）
            double deltaTime = 2.0 / 3600; // 2秒
            double efficiency = power > 0 ? system.getChargeEfficiency().doubleValue() : system.getDischargeEfficiency().doubleValue();
            double deltaSoc = (power * efficiency * deltaTime) / system.getCapacity().doubleValue();
            soc = Math.max(system.getSocMin().doubleValue(), Math.min(system.getSocMax().doubleValue(), soc + deltaSoc));
            socState.put(system.getId(), soc);
            
            data.put("soc", BigDecimal.valueOf(soc * 100).setScale(1, RoundingMode.HALF_UP));
            data.put("power", BigDecimal.valueOf(power).setScale(2, RoundingMode.HALF_UP));
            data.put("mode", mode);
            data.put("voltage", BigDecimal.valueOf(380 + Math.random() * 5).setScale(2, RoundingMode.HALF_UP));
            data.put("current", power != 0 ? BigDecimal.valueOf(Math.abs(power) * 1000 / 380 / 1.732).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO);
            data.put("temperature", BigDecimal.valueOf(25 + Math.random() * 10).setScale(1, RoundingMode.HALF_UP));
            data.put("maxChargeRate", system.getMaxChargeRate());
            data.put("maxDischargeRate", system.getMaxDischargeRate());
            data.put("socMin", system.getSocMin().multiply(BigDecimal.valueOf(100)));
            data.put("socMax", system.getSocMax().multiply(BigDecimal.valueOf(100)));
            result.add(data);
        }
        return result;
    }

    public BigDecimal getTotalPower() {
        return BigDecimal.valueOf(powerState.values().stream().mapToDouble(Double::doubleValue).sum())
            .setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 获取平均SOC
     */
    public double getAverageSoc() {
        if (socState.isEmpty()) {
            return 0.5;
        }
        return socState.values().stream().mapToDouble(Double::doubleValue).average().orElse(0.5);
    }

    /**
     * 获取总可用充电功率
     */
    public BigDecimal getTotalAvailableChargePower() {
        List<BatterySystem> systems = listSystems();
        double total = 0;
        for (BatterySystem system : systems) {
            double soc = socState.getOrDefault(system.getId(), 0.5);
            if (soc < system.getSocMax().doubleValue()) {
                total += system.getMaxChargeRate().doubleValue();
            }
        }
        return BigDecimal.valueOf(total).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 获取总可用放电功率
     */
    public BigDecimal getTotalAvailableDischargePower() {
        List<BatterySystem> systems = listSystems();
        double total = 0;
        for (BatterySystem system : systems) {
            double soc = socState.getOrDefault(system.getId(), 0.5);
            if (soc > system.getSocMin().doubleValue()) {
                total += system.getMaxDischargeRate().doubleValue();
            }
        }
        return BigDecimal.valueOf(total).setScale(2, RoundingMode.HALF_UP);
    }
}
