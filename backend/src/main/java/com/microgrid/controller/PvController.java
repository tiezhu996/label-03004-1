package com.microgrid.controller;

import com.microgrid.aspect.OpLog;
import com.microgrid.common.Result;
import com.microgrid.dto.PvSystemDTO;
import com.microgrid.entity.PvData;
import com.microgrid.entity.PvSystem;
import com.microgrid.service.PvService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pv")
@RequiredArgsConstructor
public class PvController {

    private final PvService pvService;

    @GetMapping("/systems")
    public Result<List<PvSystem>> listSystems() {
        return Result.success(pvService.listSystems());
    }

    @GetMapping("/systems/{id}")
    public Result<PvSystem> getSystem(@PathVariable Long id) {
        return Result.success(pvService.getSystem(id));
    }

    @PostMapping("/systems")
    @OpLog(value = "创建光伏系统", module = "光伏管理")
    public Result<Void> createSystem(@Valid @RequestBody PvSystemDTO dto) {
        pvService.createSystem(dto);
        return Result.success();
    }

    @PutMapping("/systems/{id}")
    @OpLog(value = "更新光伏系统", module = "光伏管理")
    public Result<Void> updateSystem(@PathVariable Long id, @Valid @RequestBody PvSystemDTO dto) {
        pvService.updateSystem(id, dto);
        return Result.success();
    }

    @GetMapping("/data/realtime")
    public Result<List<Map<String, Object>>> getRealtimeData() {
        return Result.success(pvService.getRealtimeData());
    }

    @GetMapping("/data/history")
    public Result<List<PvData>> getHistoryData(
            @RequestParam Long pvId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end) {
        return Result.success(pvService.getHistoryData(pvId, start, end));
    }
}
