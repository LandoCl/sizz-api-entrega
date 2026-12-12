package com.zigzag.sizz.integration.k40;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;
import com.zigzag.sizz.scholarship.model.ScholarshipGrant;
import com.zigzag.sizz.user.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "guide_attendance", uniqueConstraints =
        @UniqueConstraint(name = "guide_attendance_grant_date_uk", columnNames = {"grant_id", "work_date"}))
public class GuideAttendance {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "grant_id", nullable = false) private ScholarshipGrant grant;
    @Column(name = "work_date", nullable = false) private LocalDate workDate;
    @Column(name = "punch_count", nullable = false) private int punchCount;
    @Column(name = "first_punch") private LocalDateTime firstPunch;
    @Column(name = "last_punch") private LocalDateTime lastPunch;
    @Column(name = "worked_minutes", nullable = false) private long workedMinutes;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private GuideAttendanceStatus status;
    @Column(length = 1000) private String explanation;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "resolved_by") private User resolvedBy;
    @Column(name = "resolved_at") private Instant resolvedAt;

    protected GuideAttendance() {}

    public GuideAttendance(ScholarshipGrant grant, LocalDate workDate) {
        id = UuidV7.generate(); this.grant = grant; this.workDate = workDate;
    }

    public void recordPunches(java.util.List<LocalDateTime> punches) {
        if (status == GuideAttendanceStatus.INCIDENT || status == GuideAttendanceStatus.RESOLVED_WITH_HOURS
                || status == GuideAttendanceStatus.RESOLVED_ZERO) return;
        punchCount = punches.size();
        if (punchCount == 0) {
            firstPunch = null; lastPunch = null; workedMinutes = 0; status = GuideAttendanceStatus.ABSENT;
        } else if (punchCount == 1) {
            firstPunch = punches.getFirst(); lastPunch = null; workedMinutes = 0; status = GuideAttendanceStatus.INCIDENT;
        } else {
            firstPunch = punches.getFirst(); lastPunch = punches.getLast();
            workedMinutes = java.time.Duration.between(firstPunch, lastPunch).toMinutes();
            if (workedMinutes < 0) throw new IllegalArgumentException("La salida debe ser posterior a la entrada");
            status = GuideAttendanceStatus.RECORDED;
        }
    }

    public void resolve(LocalTime exitTime, String explanation, User admin) {
        if (status != GuideAttendanceStatus.INCIDENT) throw new IllegalStateException("Solo se pueden resolver incidencias pendientes");
        this.explanation = explanation.trim(); this.resolvedBy = admin; this.resolvedAt = Instant.now();
        if (exitTime == null) {
            lastPunch = null; workedMinutes = 0; status = GuideAttendanceStatus.RESOLVED_ZERO;
            return;
        }
        lastPunch = workDate.atTime(exitTime);
        workedMinutes = java.time.Duration.between(firstPunch, lastPunch).toMinutes();
        if (workedMinutes <= 0) throw new IllegalArgumentException("La salida debe ser posterior a la entrada");
        status = GuideAttendanceStatus.RESOLVED_WITH_HOURS;
    }

    public UUID getId() { return id; }
    public ScholarshipGrant getGrant() { return grant; }
    public LocalDate getWorkDate() { return workDate; }
    public int getPunchCount() { return punchCount; }
    public LocalDateTime getFirstPunch() { return firstPunch; }
    public LocalDateTime getLastPunch() { return lastPunch; }
    public long getWorkedMinutes() { return workedMinutes; }
    public GuideAttendanceStatus getStatus() { return status; }
    public String getExplanation() { return explanation; }
    public UUID getResolvedById() { return resolvedBy == null ? null : resolvedBy.getId(); }
    public Instant getResolvedAt() { return resolvedAt; }
}
