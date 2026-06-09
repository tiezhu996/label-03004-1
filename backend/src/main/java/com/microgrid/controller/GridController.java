package com.microgrid.controller;

import com.microgrid.annotation.RequireRole;
import com.microgrid.aspect.OpLog;
import com.microgrid.common.Result;
import com.microgrid.service.GridService;
import com.microgrid.service.GridExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/grid")
@RequiredArgsConstructor
public class GridController {

    private final GridService gridService;
    private final GridExportService gridExportService;

    @GetMapping("/status")
    public Result<Map<String, Object>> getStatus() {
        return Result.success(gridService.getStatus());
    }

    @PostMapping("/mode")
    @RequireRole({"ADMIN", "OPERATOR"})
    @OpLog(value = "切换电网模式", module = "电网控制")
    public Result<Void> switchMode(@RequestParam String mode) {
        gridService.switchMode(mode);
        return Result.success();
    }

    @GetMapping("/balance")
    public Result<Map<String, Object>> getBalance() {
        return Result.success(gridService.getBalance());
    }

    @PostMapping("/export")
    @RequireRole({"ADMIN"})
    @OpLog(value = "余电上网设置", module = "电网控制")
    public Result<Void> setExport(@RequestParam boolean enabled) {
        gridService.setExportEnabled(enabled);
        return Result.success();
    }

    // ==================== 电上网管理增强接口 ====================

    /**
     * 获取电上网配置
     */
    @GetMapping("/export/config")
    public Result<Map<String, Object>> getExportConfig() {
        return Result.success(gridExportService.getExportConfig());
    }

    /**
     * 更新电上网配置
     */
    @PostMapping("/export/config")
    @RequireRole({"ADMIN"})
    @OpLog(value = "更新电上网配置", module = "电网控制")
    public Result<Void> updateExportConfig(@RequestBody Map<String, Object> config) {
        gridExportService.updateExportConfig(config);
        return Result.success();
    }

    /**
     * 获取当前电价
     */
    @GetMapping("/prices/current")
    public Result<Map<String, Object>> getCurrentPrices() {
        return Result.success(gridExportService.getCurrentPrices());
    }

    /**
     * 获取24小时电价曲线
     */
    @GetMapping("/prices/curve")
    public Result<List<Map<String, Object>>> getPriceCurve() {
        return Result.success(gridExportService.getPriceCurve());
    }

    /**
     * 获取收益统计
     */
    @GetMapping("/revenue/statistics")
    public Result<Map<String, Object>> getRevenueStatistics() {
        return Result.success(gridExportService.getRevenueStatistics());
    }

    /**
     * 获取最近交易记录
     */
    @GetMapping("/transactions")
    public Result<List<Map<String, Object>>> getRecentTransactions(
            @RequestParam(defaultValue = "100") int limit) {
        return Result.success(gridExportService.getRecentTransactions(limit));
    }

    /**
     * 重置统计数据
     */
    @PostMapping("/revenue/reset")
    @RequireRole({"ADMIN"})
    @OpLog(value = "重置电力交易统计", module = "电网控制")
    public Result<Void> resetStatistics() {
        gridExportService.resetStatistics();
        return Result.success();
    }
}
