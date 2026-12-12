package com.zigzag.sizz.catalog.model;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

@Entity
@Table(name = "tariff")
public class Tariff {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "activity_id")
    private Activity activity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visitor_type_id")
    private VisitorType visitorType;

    @Column(name = "price", nullable = false)
    private Integer price;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    @Column(name = "valid_until")
    private LocalDate validUntil;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "is_season_special", nullable = false)
    private boolean seasonSpecial;

    @Column(name = "ticket_name", length = 160)
    private String ticketName;

    @Column(name = "internal_code", length = 40)
    private String internalCode;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "total_capacity")
    private Integer totalCapacity;

    @Column(name = "max_per_sale")
    private Integer maxPerSale;

    @Column(name = "sale_starts_on")
    private LocalDate saleStartsOn;

    @Column(name = "sale_ends_on")
    private LocalDate saleEndsOn;

    @Column(name = "includes_general_experiences", nullable = false)
    private boolean includesGeneralExperiences;

    protected Tariff() {}

    public boolean usesMuseumCapacity() {
        return activity == null && !seasonSpecial;
    }

    public boolean isSeasonSpecial() { return seasonSpecial; }
    public String getTicketName() { return ticketName; }
    public String getInternalCode() { return internalCode; }
    public String getDescription() { return description; }
    public Integer getTotalCapacity() { return totalCapacity; }
    public Integer getMaxPerSale() { return maxPerSale; }
    public LocalDate getSaleStartsOn() { return saleStartsOn; }
    public LocalDate getSaleEndsOn() { return saleEndsOn; }
    public boolean isIncludesGeneralExperiences() { return includesGeneralExperiences; }

    public void configureTicket(
            boolean seasonSpecial,
            String ticketName,
            String internalCode,
            String description,
            Integer totalCapacity,
            Integer maxPerSale,
            LocalDate saleStartsOn,
            LocalDate saleEndsOn,
            boolean includesGeneralExperiences) {
        this.seasonSpecial = seasonSpecial;
        this.ticketName = ticketName;
        this.internalCode = internalCode;
        this.description = description;
        this.totalCapacity = totalCapacity;
        this.maxPerSale = maxPerSale;
        this.saleStartsOn = saleStartsOn;
        this.saleEndsOn = saleEndsOn;
        this.includesGeneralExperiences = includesGeneralExperiences;
    }

    public boolean isOnSale(LocalDate today) {
        return (saleStartsOn == null || !today.isBefore(saleStartsOn))
                && (saleEndsOn == null || !today.isAfter(saleEndsOn));
    }

    public Tariff(Activity activity, VisitorType visitorType, Integer price, LocalDate validFrom, LocalDate validUntil, boolean active, Instant createdAt) {
        this.id = UuidV7.generate();
        this.activity = activity;
        this.visitorType = visitorType;
        this.price = price;
        this.validFrom = validFrom;
        this.validUntil = validUntil;
        this.active = active;
        this.createdAt = createdAt;
    }

    public String getActivityName() {
        return activity == null ? "Entrada general" : activity.getName();
    }

    public String getVisitorTypeName() {
        return visitorType == null ? "Público general" : visitorType.getName();
    }

    public UUID getId() {
        return id;
    }

    public Activity getActivity() {
        return activity;
    }

    public VisitorType getVisitorType() {
        return visitorType;
    }

    public Integer getPrice() {
        return price;
    }

    public LocalDate getValidFrom() {return validFrom;}

    public LocalDate getValidUntil() {
        return validUntil;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setPrice(Integer price) {
        this.price = price;
    }

    public void setValidFrom(LocalDate validFrom) {
        this.validFrom = validFrom;
    }

    public void setValidUntil(LocalDate validUntil) {
        this.validUntil = validUntil;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public void updateTariff(Activity activity, VisitorType visitorType, Integer price, LocalDate validFrom, LocalDate validUntil, boolean active) {
        this.activity = activity;
        this.visitorType = visitorType;
        if (price != null) {
            this.price = price;
        }
        if (validFrom != null) {
            this.validFrom = validFrom;
        }
        this.validUntil = validUntil;
        this.active = active;
    }
}
