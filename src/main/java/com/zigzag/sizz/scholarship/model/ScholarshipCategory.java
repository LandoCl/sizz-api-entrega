package com.zigzag.sizz.scholarship.model;

import java.math.BigDecimal;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "scholarship_category")
public class ScholarshipCategory {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "monthly_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal monthlyAmount;

    @Column(name = "monthly_hours", nullable = false, precision = 7, scale = 2)
    private BigDecimal monthlyHours;

    @Column(nullable = false)
    private boolean active = true;

    protected ScholarshipCategory() {}

    public ScholarshipCategory(String code, String name, BigDecimal monthlyAmount, BigDecimal monthlyHours) {
        this.id = UuidV7.generate();
        update(code, name, monthlyAmount, monthlyHours);
    }

    public void update(String code, String name, BigDecimal monthlyAmount, BigDecimal monthlyHours) {
        if (monthlyAmount.signum() < 0 || monthlyHours.signum() <= 0) {
            throw new IllegalArgumentException("El monto no puede ser negativo y las horas deben ser mayores que cero");
        }
        this.code = code.trim();
        this.name = name.trim();
        this.monthlyAmount = monthlyAmount;
        this.monthlyHours = monthlyHours;
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public BigDecimal getMonthlyAmount() { return monthlyAmount; }
    public BigDecimal getMonthlyHours() { return monthlyHours; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
