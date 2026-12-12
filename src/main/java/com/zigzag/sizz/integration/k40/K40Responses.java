package com.zigzag.sizz.integration.k40;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Instant;
import java.util.UUID;

public final class K40Responses {
    private K40Responses() {}

    public record PendingGuide(UUID studentId, String firstName, String lastName) {}
    public record ActiveGuide(UUID studentId, String terminalUserId) {}
    public record Enrollment(UUID studentId, String terminalUserId) {}
    public record DailyAttendance(UUID id, UUID grantId, String terminalUserId, LocalDate date, int punchCount,
                                  LocalDateTime firstPunch, LocalDateTime lastPunch, long workedMinutes,
                                  BigDecimal workedHours, String status, String explanation, UUID resolvedBy, Instant resolvedAt) {}
}
