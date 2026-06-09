package com.microgrid.controller;

import com.microgrid.annotation.RequireRole;
import com.microgrid.aspect.OpLog;
import com.microgrid.common.Result;
import com.microgrid.dto.LoadDTO;
import com.microgrid.entity.Load;
import com.microgrid.service.LoadService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/loads")
@RequiredArgsConstructor
public class LoadController {

    private final LoadService loadService;

    @GetMapping
    public Result<List<Load>> list() {
        return Result.success(loadService.listLoads());
    }

    @GetMapping("/{id}")
    public Result<Load> get(@PathVariable Long id) {
        return Result.success(loadService.getLoad(id));
    }

    @PostMapping
    @RequireRole({"ADMIN"})
    @OpLog(value = "创建负载", module = "负载管理")
    public Result<Void> create(@Valid @RequestBody LoadDTO dto) {
        loadService.createLoad(dto);
        return Result.success();
    }

    @PutMapping("/{id}")
    @RequireRole({"ADMIN"})
    @OpLog(value = "更新负载", module = "负载管理")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody LoadDTO dto) {
        loadService.updateLoad(id, dto);
        return Result.success();
    }

    @PostMapping("/{id}/switch")
    @RequireRole({"ADMIN", "OPERATOR"})
    @OpLog(value = "负载开关", module = "负载管理")
    public Result<Void> switchLoad(@PathVariable Long id, @RequestParam String status) {
        loadService.switchLoad(id, status);
        return Result.success();
    }

    @PostMapping("/{id}/trigger-impact")
    @RequireRole({"ADMIN", "OPERATOR"})
    @OpLog(value = "触发冲击负载", module = "负载管理")
    public Result<Void> triggerImpact(@PathVariable Long id) {
        loadService.triggerImpact(id);
        return Result.success();
    }

    @GetMapping("/data/realtime")
    public Result<List<Map<String, Object>>> getRealtimeData() {
        return Result.success(loadService.getRealtimeData());
    }
}
