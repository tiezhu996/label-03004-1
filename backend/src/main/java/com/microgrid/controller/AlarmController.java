package com.microgrid.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.microgrid.aspect.OpLog;
import com.microgrid.common.Result;
import com.microgrid.entity.Alarm;
import com.microgrid.service.AlarmService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/alarms")
@RequiredArgsConstructor
public class AlarmController {

    private final AlarmService alarmService;

    @GetMapping
    public Result<Page<Alarm>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String status) {
        return Result.success(alarmService.list(page, size, level, status));
    }

    @PutMapping("/{id}/ack")
    @OpLog(value = "确认告警", module = "告警管理")
    public Result<Void> acknowledge(@PathVariable Long id) {
        alarmService.acknowledge(id);
        return Result.success();
    }

    @PutMapping("/{id}/resolve")
    @OpLog(value = "解除告警", module = "告警管理")
    public Result<Void> resolve(@PathVariable Long id) {
        alarmService.resolve(id);
        return Result.success();
    }

    @GetMapping("/statistics")
    public Result<Map<String, Object>> getStatistics() {
        return Result.success(alarmService.getStatistics());
    }
}
