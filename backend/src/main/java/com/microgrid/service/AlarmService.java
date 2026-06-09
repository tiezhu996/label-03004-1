package com.microgrid.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.microgrid.common.BusinessException;
import com.microgrid.entity.Alarm;
import com.microgrid.mapper.AlarmMapper;
import com.microgrid.util.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AlarmService {

    private final AlarmMapper alarmMapper;

    public void createAlarm(String level, String source, Long sourceId, String message) {
        Alarm alarm = new Alarm();
        alarm.setLevel(level);
        alarm.setSource(source);
        alarm.setSourceId(sourceId);
        alarm.setMessage(message);
        alarm.setStatus("ACTIVE");
        alarm.setCreateTime(LocalDateTime.now());
        alarmMapper.insert(alarm);
        log.warn("告警产生: [{}] {} - {}", level, source, message);
    }

    public Page<Alarm> list(int page, int size, String level, String status) {
        Page<Alarm> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<Alarm> wrapper = new LambdaQueryWrapper<>();
        if (level != null && !level.isEmpty()) {
            wrapper.eq(Alarm::getLevel, level);
        }
        if (status != null && !status.isEmpty()) {
            wrapper.eq(Alarm::getStatus, status);
        }
        wrapper.orderByDesc(Alarm::getCreateTime);
        return alarmMapper.selectPage(pageParam, wrapper);
    }

    public void acknowledge(Long id) {
        Alarm alarm = alarmMapper.selectById(id);
        if (alarm == null) {
            throw new BusinessException("告警不存在");
        }
        alarm.setStatus("ACKNOWLEDGED");
        alarm.setAckUser(UserContext.getUsername());
        alarm.setAckTime(LocalDateTime.now());
        alarmMapper.updateById(alarm);
        log.info("告警确认: {} by {}", id, UserContext.getUsername());
    }

    public void resolve(Long id) {
        Alarm alarm = alarmMapper.selectById(id);
        if (alarm == null) {
            throw new BusinessException("告警不存在");
        }
        alarm.setStatus("RESOLVED");
        alarmMapper.updateById(alarm);
        log.info("告警解除: {}", id);
    }

    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        
        // 按级别统计
        stats.put("critical", alarmMapper.selectCount(
            new LambdaQueryWrapper<Alarm>().eq(Alarm::getLevel, "CRITICAL").eq(Alarm::getStatus, "ACTIVE")
        ));
        stats.put("error", alarmMapper.selectCount(
            new LambdaQueryWrapper<Alarm>().eq(Alarm::getLevel, "ERROR").eq(Alarm::getStatus, "ACTIVE")
        ));
        stats.put("warning", alarmMapper.selectCount(
            new LambdaQueryWrapper<Alarm>().eq(Alarm::getLevel, "WARNING").eq(Alarm::getStatus, "ACTIVE")
        ));
        stats.put("info", alarmMapper.selectCount(
            new LambdaQueryWrapper<Alarm>().eq(Alarm::getLevel, "INFO").eq(Alarm::getStatus, "ACTIVE")
        ));
        
        // 总计
        stats.put("totalActive", alarmMapper.selectCount(
            new LambdaQueryWrapper<Alarm>().eq(Alarm::getStatus, "ACTIVE")
        ));
        stats.put("totalAcknowledged", alarmMapper.selectCount(
            new LambdaQueryWrapper<Alarm>().eq(Alarm::getStatus, "ACKNOWLEDGED")
        ));
        
        return stats;
    }

    /**
     * 检查系统状态并生成告警
     */
    public void checkAndGenerateAlarms(Map<String, Object> gridStatus) {
        // 检查电压稳定性
        Boolean voltageStable = (Boolean) gridStatus.get("voltageStable");
        if (voltageStable != null && !voltageStable) {
            createAlarm("WARNING", "GRID", null, "电压偏离正常范围(±5%)");
        }
        
        // 检查频率稳定性
        Boolean frequencyStable = (Boolean) gridStatus.get("frequencyStable");
        if (frequencyStable != null && !frequencyStable) {
            createAlarm("ERROR", "GRID", null, "频率偏离正常范围(50Hz±0.2Hz)");
        }
    }
}
