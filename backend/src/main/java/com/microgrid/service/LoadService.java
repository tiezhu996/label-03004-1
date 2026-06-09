package com.microgrid.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.microgrid.common.BusinessException;
import com.microgrid.dto.LoadDTO;
import com.microgrid.entity.Load;
import com.microgrid.entity.LoadData;
import com.microgrid.mapper.LoadDataMapper;
import com.microgrid.mapper.LoadMapper;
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
public class LoadService {

    private final LoadMapper loadMapper;
    private final LoadDataMapper loadDataMapper;
    private final ElectricalSimulationService electricalSimService;
    
    // 冲击负载状态
    private final Map<Long, Long> impactStartTime = new ConcurrentHashMap<>();

    public List<Load> listLoads() {
        return loadMapper.selectList(new LambdaQueryWrapper<Load>().orderByDesc(Load::getPriority));
    }

    public Load getLoad(Long id) {
        Load load = loadMapper.selectById(id);
        if (load == null) {
            throw new BusinessException("负载不存在");
        }
        return load;
    }

    public void createLoad(LoadDTO dto) {
        Load load = new Load();
        load.setName(dto.getName());
        load.setType(dto.getType());
        load.setRatedPower(dto.getRatedPower());
        load.setPriority(dto.getPriority());
        load.setIsSheddable(dto.getIsSheddable());
        load.setIsImpact(dto.getIsImpact());
        load.setImpactPeakPower(dto.getImpactPeakPower());
        load.setImpactDuration(dto.getImpactDuration());
        load.setStatus("ON");
        load.setCreateTime(LocalDateTime.now());
        loadMapper.insert(load);
        log.info("创建负载: {}", dto.getName());
    }

    public void updateLoad(Long id, LoadDTO dto) {
        Load load = getLoad(id);
        load.setName(dto.getName());
        load.setType(dto.getType());
        load.setRatedPower(dto.getRatedPower());
        load.setPriority(dto.getPriority());
        load.setIsSheddable(dto.getIsSheddable());
        load.setIsImpact(dto.getIsImpact());
        load.setImpactPeakPower(dto.getImpactPeakPower());
        load.setImpactDuration(dto.getImpactDuration());
        loadMapper.updateById(load);
        log.info("更新负载: {}", load.getName());
    }

    public void switchLoad(Long id, String status) {
        Load load = getLoad(id);
        if (!"ON".equals(status) && !"OFF".equals(status)) {
            throw new BusinessException("无效的状态值");
        }
        load.setStatus(status);
        loadMapper.updateById(load);
        log.info("负载{}状态切换为: {}", load.getName(), status);
    }

    public void triggerImpact(Long id) {
        Load load = getLoad(id);
        if (load.getIsImpact() != 1) {
            throw new BusinessException("该负载不是冲击性负载");
        }
        impactStartTime.put(id, System.currentTimeMillis());
        log.info("触发冲击负载: {}", load.getName());
    }

    public List<Map<String, Object>> getRealtimeData() {
        List<Load> loads = listLoads();
        List<Map<String, Object>> result = new ArrayList<>();
        long now = System.currentTimeMillis();
        
        for (Load load : loads) {
            Map<String, Object> data = new HashMap<>();
            data.put("id", load.getId());
            data.put("name", load.getName());
            data.put("type", load.getType());
            data.put("ratedPower", load.getRatedPower());
            data.put("priority", load.getPriority());
            data.put("isSheddable", load.getIsSheddable());
            data.put("isImpact", load.getIsImpact());
            data.put("status", load.getStatus());
            
            double power = 0;
            if ("ON".equals(load.getStatus())) {
                // 基础负载波动
                double baseLoad = load.getRatedPower().doubleValue() * (0.6 + Math.random() * 0.4);
                
                // 检查冲击负载
                if (load.getIsImpact() == 1 && impactStartTime.containsKey(load.getId())) {
                    long elapsed = now - impactStartTime.get(load.getId());
                    int duration = load.getImpactDuration() != null ? load.getImpactDuration() * 1000 : 30000;
                    if (elapsed < duration) {
                        // 冲击期间
                        double progress = (double) elapsed / duration;
                        double peakPower = load.getImpactPeakPower() != null ? load.getImpactPeakPower().doubleValue() : baseLoad * 5;
                        // 冲击曲线：快速上升，缓慢下降
                        if (progress < 0.1) {
                            power = baseLoad + (peakPower - baseLoad) * (progress / 0.1);
                        } else {
                            power = peakPower - (peakPower - baseLoad) * ((progress - 0.1) / 0.9);
                        }
                    } else {
                        impactStartTime.remove(load.getId());
                        power = baseLoad;
                    }
                } else {
                    power = baseLoad;
                }
            }
            
            data.put("power", BigDecimal.valueOf(power).setScale(2, RoundingMode.HALF_UP));
            
            // 使用统一电气仿真服务计算电压电流
            String loadType = load.getType() != null ? load.getType() : "OTHER";
            Map<String, BigDecimal> elecParams = electricalSimService.getLoadElectricalParams(power, loadType, load.getId());
            data.put("voltage", elecParams.get("voltage"));
            data.put("current", elecParams.get("current"));
            data.put("powerFactor", elecParams.get("powerFactor"));
            result.add(data);
        }
        return result;
    }

    public BigDecimal getTotalPower() {
        List<Map<String, Object>> data = getRealtimeData();
        return data.stream()
            .map(d -> (BigDecimal) d.get("power"))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Map<String, BigDecimal> getPowerByType() {
        List<Map<String, Object>> data = getRealtimeData();
        Map<String, BigDecimal> result = new HashMap<>();
        for (Map<String, Object> d : data) {
            String type = (String) d.get("type");
            BigDecimal power = (BigDecimal) d.get("power");
            result.merge(type, power, BigDecimal::add);
        }
        return result;
    }

    /**
     * 获取可切除负载列表（按优先级排序）
     */
    public List<Load> getSheddableLoads() {
        return loadMapper.selectList(
            new LambdaQueryWrapper<Load>()
                .eq(Load::getIsSheddable, 1)
                .eq(Load::getStatus, "ON")
                .orderByAsc(Load::getPriority)
        );
    }

    /**
     * 获取已切除的负载列表（按优先级排序）
     */
    public List<Load> getShedLoads() {
        return loadMapper.selectList(
            new LambdaQueryWrapper<Load>()
                .eq(Load::getIsSheddable, 1)
                .eq(Load::getStatus, "OFF")
                .orderByDesc(Load::getPriority)
        );
    }

    /**
     * 按优先级切除负载以减少指定功率
     * @param targetReduction 目标减少功率(kW)
     * @return 实际减少的功率
     */
    public BigDecimal shedLoadsByPriority(BigDecimal targetReduction) {
        List<Load> sheddableLoads = getSheddableLoads();
        BigDecimal reducedPower = BigDecimal.ZERO;
        
        for (Load load : sheddableLoads) {
            if (reducedPower.compareTo(targetReduction) >= 0) {
                break;
            }
            
            load.setStatus("OFF");
            loadMapper.updateById(load);
            reducedPower = reducedPower.add(load.getRatedPower());
            log.info("自动切除负载: {} (优先级:{}, 功率:{}kW)", 
                load.getName(), load.getPriority(), load.getRatedPower());
        }
        
        return reducedPower;
    }

    /**
     * 按优先级恢复负载
     * @param maxRestore 最大恢复功率(kW)
     * @return 实际恢复的功率
     */
    public BigDecimal restoreLoadsByPriority(BigDecimal maxRestore) {
        List<Load> shedLoads = getShedLoads();
        BigDecimal restoredPower = BigDecimal.ZERO;
        
        for (Load load : shedLoads) {
            if (restoredPower.add(load.getRatedPower()).compareTo(maxRestore) > 0) {
                break;
            }
            
            load.setStatus("ON");
            loadMapper.updateById(load);
            restoredPower = restoredPower.add(load.getRatedPower());
            log.info("自动恢复负载: {} (优先级:{}, 功率:{}kW)",
                load.getName(), load.getPriority(), load.getRatedPower());
        }
        
        return restoredPower;
    }

    /**
     * 检测是否有冲击负载正在发生
     */
    public boolean hasActiveImpactLoad() {
        long now = System.currentTimeMillis();
        for (Map.Entry<Long, Long> entry : impactStartTime.entrySet()) {
            Load load = loadMapper.selectById(entry.getKey());
            if (load != null && load.getImpactDuration() != null) {
                long elapsed = now - entry.getValue();
                if (elapsed < load.getImpactDuration() * 1000L) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 获取当前冲击负载的峰值功率
     */
    public BigDecimal getActiveImpactPower() {
        long now = System.currentTimeMillis();
        BigDecimal totalImpact = BigDecimal.ZERO;
        
        for (Map.Entry<Long, Long> entry : impactStartTime.entrySet()) {
            Load load = loadMapper.selectById(entry.getKey());
            if (load != null && load.getImpactDuration() != null && load.getImpactPeakPower() != null) {
                long elapsed = now - entry.getValue();
                if (elapsed < load.getImpactDuration() * 1000L) {
                    totalImpact = totalImpact.add(load.getImpactPeakPower());
                }
            }
        }
        return totalImpact;
    }
}
