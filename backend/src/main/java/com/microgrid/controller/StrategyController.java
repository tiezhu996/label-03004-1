package com.microgrid.controller;

import com.microgrid.annotation.RequireRole;
import com.microgrid.aspect.OpLog;
import com.microgrid.common.Result;
import com.microgrid.dto.StrategyDTO;
import com.microgrid.entity.ControlStrategy;
import com.microgrid.service.ControlService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/strategies")
@RequiredArgsConstructor
public class StrategyController {

    private final ControlService controlService;

    @GetMapping
    public Result<List<ControlStrategy>> list() {
        return Result.success(controlService.listStrategies());
    }

    @GetMapping("/{id}")
    public Result<ControlStrategy> get(@PathVariable Long id) {
        return Result.success(controlService.getStrategy(id));
    }

    @PostMapping
    @RequireRole({"ADMIN"})
    @OpLog(value = "创建控制策略", module = "策略管理")
    public Result<Void> create(@Valid @RequestBody StrategyDTO dto) {
        controlService.createStrategy(dto);
        return Result.success();
    }

    @PutMapping("/{id}")
    @RequireRole({"ADMIN"})
    @OpLog(value = "更新控制策略", module = "策略管理")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody StrategyDTO dto) {
        controlService.updateStrategy(id, dto);
        return Result.success();
    }

    @PostMapping("/{id}/activate")
    @RequireRole({"ADMIN", "OPERATOR"})
    @OpLog(value = "激活控制策略", module = "策略管理")
    public Result<Void> activate(@PathVariable Long id) {
        controlService.activateStrategy(id);
        return Result.success();
    }

    @GetMapping("/active")
    public Result<ControlStrategy> getActive() {
        return Result.success(controlService.getActiveStrategy());
    }

    @PostMapping("/execute")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<Map<String, Object>> execute(@RequestParam double powerImbalance) {
        return Result.success(controlService.executeControl(powerImbalance));
    }
}
