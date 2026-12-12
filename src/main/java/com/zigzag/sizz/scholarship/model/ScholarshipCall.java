package com.zigzag.sizz.scholarship.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "scholarship_call")
public class ScholarshipCall {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false)
    private ScholarshipPeriod period;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "opens_on", nullable = false)
    private LocalDate opensOn;

    @Column(name = "closes_on", nullable = false)
    private LocalDate closesOn;

    @Column(name = "duration_months", nullable = false)
    private int durationMonths;

    @Column(name = "total_budget", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalBudget;

    @Column(name = "committed_budget", nullable = false, precision = 14, scale = 2)
    private BigDecimal committedBudget = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CallStatus status = CallStatus.DRAFT;

    @ElementCollection
    @CollectionTable(name = "scholarship_call_type", joinColumns = @JoinColumn(name = "call_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "application_type", nullable = false, length = 20)
    private Set<ApplicationType> applicationTypes = new HashSet<>();

    @ManyToMany
    @JoinTable(name = "scholarship_call_category",
            joinColumns = @JoinColumn(name = "call_id"),
            inverseJoinColumns = @JoinColumn(name = "category_id"))
    private Set<ScholarshipCategory> categories = new HashSet<>();

    protected ScholarshipCall() {}

    public ScholarshipCall(ScholarshipPeriod period, String name, LocalDate opensOn, LocalDate closesOn,
                           int durationMonths, BigDecimal totalBudget, Set<ApplicationType> applicationTypes,
                           Set<ScholarshipCategory> categories) {
        this.id = UuidV7.generate();
        this.period = period;
        this.name = name.trim();
        this.opensOn = opensOn;
        this.closesOn = closesOn;
        this.durationMonths = durationMonths;
        this.totalBudget = totalBudget;
        this.applicationTypes = new HashSet<>(applicationTypes);
        this.categories = new HashSet<>(categories);
        if (opensOn.isAfter(closesOn) || durationMonths < 1 || totalBudget.signum() < 0
                || this.applicationTypes.isEmpty() || this.categories.isEmpty()) {
            throw new IllegalArgumentException("La convocatoria requiere fechas, duración, presupuesto, modalidades y categorías válidas");
        }
    }

    public BigDecimal availableBudget() { return totalBudget.subtract(committedBudget); }

    public void reserve(BigDecimal amount) {
        if (amount.compareTo(availableBudget()) > 0) {
            throw new IllegalArgumentException("El otorgamiento excede el presupuesto disponible");
        }
        committedBudget = committedBudget.add(amount);
    }

    public void changeStatus(CallStatus next) {
        boolean valid = (status == CallStatus.DRAFT && (next == CallStatus.OPEN || next == CallStatus.CLOSED))
                || (status == CallStatus.OPEN && (next == CallStatus.PAUSED || next == CallStatus.CLOSED))
                || (status == CallStatus.PAUSED && (next == CallStatus.OPEN || next == CallStatus.CLOSED));
        if (!valid) {
            throw new IllegalArgumentException("Transición de estado de convocatoria no permitida");
        }
        status = next;
    }

    public void updateGeneral(String name, LocalDate opensOn, LocalDate closesOn, int durationMonths, BigDecimal totalBudget) {
        if (status != CallStatus.DRAFT && status != CallStatus.PAUSED) {
            throw new IllegalArgumentException("Pausa la convocatoria antes de corregir sus datos");
        }
        if (name == null || name.isBlank() || opensOn.isAfter(closesOn) || durationMonths < 1
                || totalBudget.compareTo(committedBudget) < 0) {
            throw new IllegalArgumentException("Revisa el nombre, las fechas, la duración y el presupuesto comprometido");
        }
        this.name = name.trim();
        this.opensOn = opensOn;
        this.closesOn = closesOn;
        this.durationMonths = durationMonths;
        this.totalBudget = totalBudget;
    }

    public void updateConfiguration(Set<ApplicationType> applicationTypes, Set<ScholarshipCategory> categories) {
        if (status != CallStatus.DRAFT && status != CallStatus.PAUSED) {
            throw new IllegalArgumentException("Pausa la convocatoria antes de corregir su configuración");
        }
        if (applicationTypes.isEmpty() || categories.isEmpty()) {
            throw new IllegalArgumentException("Selecciona al menos una modalidad y categoría");
        }
        this.applicationTypes = new HashSet<>(applicationTypes);
        this.categories = new HashSet<>(categories);
    }

    public UUID getId() { return id; }
    public ScholarshipPeriod getPeriod() { return period; }
    public String getName() { return name; }
    public LocalDate getOpensOn() { return opensOn; }
    public LocalDate getClosesOn() { return closesOn; }
    public int getDurationMonths() { return durationMonths; }
    public BigDecimal getTotalBudget() { return totalBudget; }
    public BigDecimal getCommittedBudget() { return committedBudget; }
    public CallStatus getStatus() { return status; }
    public Set<ApplicationType> getApplicationTypes() { return Set.copyOf(applicationTypes); }
    public Set<ScholarshipCategory> getCategories() { return Set.copyOf(categories); }
}
