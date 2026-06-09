package com.microgrid.controller;

import com.microgrid.common.Result;
import com.microgrid.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

/**
 * 运行报告控制器
 */
@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    /**
     * 获取日报数据
     */
    @GetMapping("/daily")
    public Result<Map<String, Object>> getDailyReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.success(reportService.generateDailyReport(date));
    }

    /**
     * 获取月报数据
     */
    @GetMapping("/monthly")
    public Result<Map<String, Object>> getMonthlyReport(
            @RequestParam int year, @RequestParam int month) {
        return Result.success(reportService.generateMonthlyReport(year, month));
    }

    /**
     * 导出日报Excel
     */
    @GetMapping("/daily/export")
    public ResponseEntity<byte[]> exportDailyReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) throws Exception {
        Map<String, Object> data = reportService.generateDailyReport(date);
        byte[] excel = reportService.exportToExcel(data);
        
        String filename = "microgrid_daily_report_" + date + ".xlsx";
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename)
            .contentType(MediaType.APPLICATION_OCTET_STREAM)
            .body(excel);
    }

    /**
     * 导出月报Excel
     */
    @GetMapping("/monthly/export")
    public ResponseEntity<byte[]> exportMonthlyReport(
            @RequestParam int year, @RequestParam int month) throws Exception {
        Map<String, Object> data = reportService.generateMonthlyReport(year, month);
        byte[] excel = reportService.exportToExcel(data);
        
        String filename = "microgrid_monthly_report_" + year + "_" + month + ".xlsx";
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename)
            .contentType(MediaType.APPLICATION_OCTET_STREAM)
            .body(excel);
    }
}
