package com.microgrid.controller;

import com.microgrid.aspect.OpLog;
import com.microgrid.common.Result;
import com.microgrid.dto.WindSystemDTO;
import com.microgrid.entity.WindData;
import com.microgrid.entity.WindSystem;
import com.microgrid.service.WindService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/wind")
@RequiredArgsConstructor
public class WindController {

    private final WindService windService;

    @GetMapping("/systems")
    public Result<List<WindSystem>> listSystems() {
        return Result.success(windService.listSystems());
    }

    @GetMapping("/systems/{id}")
    public Result<WindSystem> getSystem(@PathVariable Long id) {
        return Result.success(windService.getSystem(id));
    }

    @PostMapping("/systems")
    @OpLog(value = "创建风电系统", module = "风电管理")
    public Result<Void> createSystem(@Valid @RequestBody WindSystemDTO dto) {
        windService.createSystem(dto);
        return Result.success();
    }

    @PutMapping("/systems/{id}")
    @OpLog(value = "更新风电系统", module = "风电管理")
    public Result<Void> updateSystem(@PathVariable Long id, @Valid @RequestBody WindSystemDTO dto) {
        windService.updateSystem(id, dto);
        return Result.success();
    }

    @GetMapping("/data/realtime")
    public Result<List<Map<String, Object>>> getRealtimeData() {
        return Result.success(windService.getRealtimeData());
    }

    @GetMapping("/data/history")
    public Result<List<WindData>> getHistoryData(
            @RequestParam Long windId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end) {
        return Result.success(windService.getHistoryData(windId, start, end));
    }
}
