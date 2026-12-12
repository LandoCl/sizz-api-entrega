package com.zigzag.sizz.scholarship.model;

import java.math.BigDecimal;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "scholarship_monthly_hours", uniqueConstraints =
        @UniqueConstraint(name = "scholarship_monthly_hours_grant_month_uk", columnNames = {"grant_id", "month_number"}))
public class ScholarshipMonthlyHours {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "grant_id", nullable = false) private ScholarshipGrant grant;
    @Column(name = "month_number", nullable = false) private int monthNumber;
    @Column(name = "clock_hours", nullable = false, precision = 8, scale = 2) private BigDecimal clockHours = BigDecimal.ZERO;
    @Column(name = "extra_hours", nullable = false, precision = 8, scale = 2) private BigDecimal extraHours = BigDecimal.ZERO;
    @Column(name = "carried_in_hours", nullable = false, precision = 8, scale = 2) private BigDecimal carriedInHours = BigDecimal.ZERO;
    @Column(name = "carried_out_hours", nullable = false, precision = 8, scale = 2) private BigDecimal carriedOutHours = BigDecimal.ZERO;

    protected ScholarshipMonthlyHours() {}
    public ScholarshipMonthlyHours(ScholarshipGrant grant, int monthNumber) {
        this.id = UuidV7.generate(); this.grant = grant; this.monthNumber = monthNumber;
    }
    public void recordClockHours(BigDecimal hours) { clockHours = hours; }
    public void addExtraHours(BigDecimal hours) { extraHours = extraHours.add(hours); }
    public void addCarriedInHours(BigDecimal hours) { carriedInHours = carriedInHours.add(hours); }
    public void addCarriedOutHours(BigDecimal hours) { carriedOutHours = carriedOutHours.add(hours); }
    public UUID getId() { return id; }
    public ScholarshipGrant getGrant() { return grant; }
    public int getMonthNumber() { return monthNumber; }
    public BigDecimal getClockHours() { return clockHours; }
    public BigDecimal getExtraHours() { return extraHours; }
    public BigDecimal getCarriedInHours() { return carriedInHours; }
    public BigDecimal getCarriedOutHours() { return carriedOutHours; }
}
