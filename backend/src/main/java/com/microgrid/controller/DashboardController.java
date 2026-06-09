package com.microgrid.controller;

import com.microgrid.common.Result;
import com.microgrid.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/overview")
    public Result<Map<String, Object>> getOverview() {
        return Result.success(dashboardService.getOverview());
    }

    @GetMapping("/topology")
    public Result<Map<String, Object>> getTopology() {
        return Result.success(dashboardService.getTopology());
    }

    @GetMapping("/trends")
    public Result<Map<String, Object>> getTrends(
            @RequestParam(defaultValue = "all") String type,
            @RequestParam(defaultValue = "24") int hours) {
        return Result.success(dashboardService.getTrends(type, hours));
    }
}
