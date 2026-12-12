package com.zigzag.sizz.reports.dto;

import java.time.LocalDate;
import java.util.List;

public record WeeklyReportPoint(LocalDate startDate, LocalDate endDate, long value, List<VisitorCount> visitors) {
    public record VisitorCount(String code, String name, long count) {}
}
