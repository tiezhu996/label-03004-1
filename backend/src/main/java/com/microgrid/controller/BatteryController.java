package com.microgrid.controller;

import com.microgrid.annotation.RequireRole;
import com.microgrid.aspect.OpLog;
import com.microgrid.common.Result;
import com.microgrid.dto.BatterySystemDTO;
import com.microgrid.entity.BatterySystem;
import com.microgrid.service.BatteryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/battery")
@RequiredArgsConstructor
@Validated
public class BatteryController {

    private final BatteryService batteryService;

    @GetMapping("/systems")
    public Result<List<BatterySystem>> listSystems() {
        return Result.success(batteryService.listSystems());
    }

    @GetMapping("/systems/{id}")
    public Result<BatterySystem> getSystem(@PathVariable Long id) {
        return Result.success(batteryService.getSystem(id));
    }

    @PostMapping("/systems")
    @RequireRole({"ADMIN"})
    @OpLog(value = "创建储能系统", module = "储能管理")
    public Result<Void> createSystem(@Valid @RequestBody BatterySystemDTO dto) {
        batteryService.createSystem(dto);
        return Result.success();
    }

    @PutMapping("/systems/{id}")
    @RequireRole({"ADMIN"})
    @OpLog(value = "更新储能系统", module = "储能管理")
    public Result<Void> updateSystem(@PathVariable Long id, @Valid @RequestBody BatterySystemDTO dto) {
        batteryService.updateSystem(id, dto);
        return Result.success();
    }

    @PostMapping("/systems/{id}/charge")
    @RequireRole({"ADMIN", "OPERATOR"})
    @OpLog(value = "储能充电", module = "储能管理")
    public Result<Void> charge(
            @PathVariable Long id, 
            @RequestParam @NotNull(message = "充电功率不能为空") 
            @DecimalMin(value = "0.1", message = "充电功率不能小于0.1kW") 
            @DecimalMax(value = "10000", message = "充电功率不能超过10000kW") BigDecimal power) {
        batteryService.charge(id, power);
        return Result.success();
    }

    @PostMapping("/systems/{id}/discharge")
    @RequireRole({"ADMIN", "OPERATOR"})
    @OpLog(value = "储能放电", module = "储能管理")
    public Result<Void> discharge(
            @PathVariable Long id, 
            @RequestParam @NotNull(message = "放电功率不能为空") 
            @DecimalMin(value = "0.1", message = "放电功率不能小于0.1kW") 
            @DecimalMax(value = "10000", message = "放电功率不能超过10000kW") BigDecimal power) {
        batteryService.discharge(id, power);
        return Result.success();
    }

    @PostMapping("/systems/{id}/standby")
    @RequireRole({"ADMIN", "OPERATOR"})
    @OpLog(value = "储能待机", module = "储能管理")
    public Result<Void> standby(@PathVariable Long id) {
        batteryService.standby(id);
        return Result.success();
    }

    @GetMapping("/data/realtime")
    public Result<List<Map<String, Object>>> getRealtimeData() {
        return Result.success(batteryService.getRealtimeData());
    }
}
