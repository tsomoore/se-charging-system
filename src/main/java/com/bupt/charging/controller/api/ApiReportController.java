package com.bupt.charging.controller.api;

import com.bupt.charging.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ApiReportController {

    private final ReportService reportService;

    @GetMapping
    public ResponseEntity<?> getReports() {
        return ResponseEntity.ok(java.util.Map.of(
                "daily", reportService.dailyReport(),
                "weekly", reportService.weeklyReport(),
                "monthly", reportService.monthlyReport()
        ));
    }
}
