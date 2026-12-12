package com.zigzag.sizz.scholarship.model;

import java.time.LocalDate;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "scholarship_period")
public class ScholarshipPeriod {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 120)
    private String name;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(nullable = false)
    private boolean active = true;

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    protected ScholarshipPeriod() {}

    public ScholarshipPeriod(String name, LocalDate startDate, LocalDate endDate) {
        this.id = UuidV7.generate();
        this.name = name;
        this.startDate = startDate;
        this.endDate = endDate;
        validateDates();
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }

    private void validateDates() {
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("La fecha inicial del periodo debe ser anterior a la final");
        }
    }
}
