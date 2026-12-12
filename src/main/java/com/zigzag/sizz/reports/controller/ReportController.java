package com.zigzag.sizz.reports.controller;

import com.zigzag.sizz.reports.dto.WeeklyReportPoint;
import com.zigzag.sizz.reports.service.WeeklyReportService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/reports")
public class ReportController {
    private final WeeklyReportService reports;

    public ReportController(WeeklyReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/{report}/weekly")
    public List<WeeklyReportPoint> weekly(@PathVariable String report, @RequestParam(defaultValue = "4") int weeks) {
        if (weeks != 4 && weeks != 8) {
            throw new IllegalArgumentException("Selecciona un periodo de 4 u 8 semanas.");
        }
        return reports.get(report, weeks);
    }
}
