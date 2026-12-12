package com.zigzag.sizz.scholarship.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

import com.zigzag.sizz.user.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "scholarship_grant", uniqueConstraints =
        @UniqueConstraint(name = "scholarship_grant_student_period_uk", columnNames = {"student_id", "period_id"}))
public class ScholarshipGrant {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "call_id", nullable = false)
    private ScholarshipCall call;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false)
    private ScholarshipPeriod period;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private ScholarshipCategory category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "granted_by", nullable = false)
    private User grantedBy;

    @Column(name = "category_code_snapshot", nullable = false, length = 40)
    private String categoryCodeSnapshot;

    @Column(name = "category_name_snapshot", nullable = false, length = 100)
    private String categoryNameSnapshot;

    @Column(name = "monthly_amount_snapshot", nullable = false, precision = 14, scale = 2)
    private BigDecimal monthlyAmountSnapshot;

    @Column(name = "monthly_hours_snapshot", nullable = false, precision = 7, scale = 2)
    private BigDecimal monthlyHoursSnapshot;

    @Column(name = "duration_months", nullable = false)
    private int durationMonths;

    @Column(name = "committed_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal committedAmount;

    @Column(name = "awarded_at", nullable = false)
    private Instant awardedAt;

    protected ScholarshipGrant() {}

    public ScholarshipGrant(ScholarshipCall call, User student, ScholarshipCategory category, User grantedBy) {
        id = UuidV7.generate();
        this.call = call;
        this.student = student;
        this.period = call.getPeriod();
        this.category = category;
        this.grantedBy = grantedBy;
        categoryCodeSnapshot = category.getCode();
        categoryNameSnapshot = category.getName();
        monthlyAmountSnapshot = category.getMonthlyAmount();
        monthlyHoursSnapshot = category.getMonthlyHours();
        durationMonths = call.getDurationMonths();
        committedAmount = monthlyAmountSnapshot.multiply(BigDecimal.valueOf(durationMonths));
        awardedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getCallId() { return call.getId(); }
    public UUID getStudentId() { return student.getId(); }
    public User getStudent() { return student; }
    public ScholarshipPeriod getPeriod() { return period; }
    public String getCategoryCodeSnapshot() { return categoryCodeSnapshot; }
    public String getCategoryNameSnapshot() { return categoryNameSnapshot; }
    public BigDecimal getMonthlyAmountSnapshot() { return monthlyAmountSnapshot; }
    public BigDecimal getMonthlyHoursSnapshot() { return monthlyHoursSnapshot; }
    public int getDurationMonths() { return durationMonths; }
    public BigDecimal getCommittedAmount() { return committedAmount; }
    public Instant getAwardedAt() { return awardedAt; }
}
