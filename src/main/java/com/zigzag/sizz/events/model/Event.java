package com.zigzag.sizz.events.model;

import java.time.Instant;
import java.util.UUID;

import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;




@Entity
@Table(name = "event")
public class Event {

    @Id
    private UUID id;

    @Column(nullable = false, length = 300)
    private String title;

    // "text" en la migración; sin esto Hibernate asumiría varchar(255)
    @Column(columnDefinition = "text")
    private String description;

    @Column(length = 60)
    private String category;

    @Column(length = 60)
    private String audience;

    @Column(length = 200)
    private String venue;

    // La V5 permite start_date vacío (borradores), por eso sin nullable = false
    @Column(name = "start_date")
    private Instant startDate;

    @Column(name = "end_date")
    private Instant endDate;

    // Integer (no int) porque puede quedar vacío en eventos sin límite de cupo
    private Integer capacity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EventStatus status;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "closes_at")
    private Instant closesAt;

    // UUID simple: la llave foránea a app_user ya la garantiza la base de datos
    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    // para los centavos
    @Column(name = "cost_cents", nullable = false)
    private long costCents;

    // JPA necesita un constructor vacío para armar objetos al leer la base
    protected Event() {
    }

    public Event(String title, String description, String category, String audience,
                 String venue, Instant startDate, Instant endDate, Integer capacity,
                 Long costCents, UUID createdBy) {
        this.id = UuidV7.generate();
        this.title = title;
        this.description = description;
        this.category = category;
        this.audience = audience;
        this.venue = venue;
        this.startDate = startDate;
        this.endDate = endDate;
        this.capacity = capacity;
        this.costCents = costCents != null ? costCents : 0;
        this.status = EventStatus.DRAFT;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public UUID getId() { return id; }

    public String getTitle() { return title; }

    public String getDescription() { return description; }

    public String getCategory() { return category; }

    public String getAudience() { return audience; }

    public String getVenue() { return venue; }

    public Instant getStartDate() { return startDate; }

    public Instant getEndDate() { return endDate; }

    public Integer getCapacity() { return capacity; }

    public long getCostCents() { return costCents; }

    public EventStatus getStatus() { return status; }

    public Instant getPublishedAt() { return publishedAt; }

    public Instant getClosesAt() { return closesAt; }

    public UUID getCreatedBy() { return createdBy; }

    public Instant getCreatedAt() { return createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }

    
    public void publish() {
        this.status = EventStatus.PUBLISHED;
        this.publishedAt = Instant.now();
        this.updatedAt = this.publishedAt;
    }
        
    public void update(String title, String description, String category, String audience,
                       String venue, Instant startDate, Instant endDate, Integer capacity,
                       Long costCents) {
        this.title = title;
        this.description = description;
        this.category = category;
        this.audience = audience;
        this.venue = venue;
        this.startDate = startDate;
        this.endDate = endDate;
        this.capacity = capacity;
        this.costCents = costCents != null ? costCents : 0;
        this.updatedAt = Instant.now();
    }
}
