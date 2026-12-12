package com.zigzag.sizz.catalog.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

@Entity
@Table(name="activity")
public class Activity {
    @Id
    private UUID id;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "duration_minutes", nullable = false)
    private int duration;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "topic", nullable = false)
    private String topic;

    @Column(name = "min_age")
    private Integer minAge;

    @Column(name = "max_age")
    private Integer maxAge;

    @Column(name = "max_capacity")
    private Integer maxCapacity;

    @Column(name = "location", length = 100)
    private String location;

    @Column(name = "target_audience", length = 50)
    private String targetAudience;

    @Column(name = "status", nullable = false, length = 30)
    private String status = "DRAFT";

    @Column(name = "catalog_order", nullable = false)
    private int catalogOrder = 0;

    @Column(name = "color", length = 20)
    private String color;

    @Column(name = "tag", length = 50)
    private String tag;

    @Column(name = "show_in_catalog", nullable = false)
    private boolean showInCatalog = true;

    @Column(name = "is_reservable", nullable = false)
    private boolean isReservable = true;

    protected Activity() {}

    public Activity(String name, String description, int duration, boolean active,
                    Instant createdAt, Instant updatedAt, String topic, Integer minAge, Integer maxAge,
                    Integer maxCapacity, String location, String targetAudience, String status,
                    int catalogOrder, String color, String tag, boolean showInCatalog, boolean isReservable) {
        this.id = UuidV7.generate();
        this.name = name;
        this.description = description;
        this.duration = duration;
        this.active = active;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.topic = topic;
        this.minAge = minAge;
        this.maxAge = maxAge;
        this.maxCapacity = maxCapacity;
        this.location = location;
        this.targetAudience = targetAudience;
        this.status = status != null ? status : "DRAFT";
        this.catalogOrder = catalogOrder;
        this.color = color;
        this.tag = tag;
        this.showInCatalog = showInCatalog;
        this.isReservable = isReservable;
    }

    public Activity(String name, String description, int duration, boolean active,
                    Instant createdAt, Instant updatedAt, String topic, Integer minAge, Integer maxAge) {
        this(name, description, duration, active, createdAt, updatedAt, topic, minAge, maxAge,
             null, null, null, "DRAFT", 0, null, null, true, true);
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public int getDuration() {
        return duration;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public String getTopic() {
        return topic;
    }

    public Integer getMinAge() {
        return minAge;
    }

    public Integer getMaxAge() {
        return maxAge;
    }

    public Integer getMaxCapacity() {
        return maxCapacity;
    }

    public String getLocation() {
        return location;
    }

    public String getTargetAudience() {
        return targetAudience;
    }

    public String getStatus() {
        return status;
    }

    public int getCatalogOrder() {
        return catalogOrder;
    }

    public String getColor() {
        return color;
    }

    public String getTag() {
        return tag;
    }

    public boolean isShowInCatalog() {
        return showInCatalog;
    }

    public boolean isReservable() {
        return isReservable;
    }
    public void setName(String name) {
        this.name = name;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setDuration(int duration) {
        this.duration = duration;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public void setMinAge(Integer minAge) {
        this.minAge = minAge;
    }

    public void setMaxAge(Integer maxAge) {
        this.maxAge = maxAge;
    }

    public void setMaxCapacity(Integer maxCapacity) {
        this.maxCapacity = maxCapacity;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public void setTargetAudience(String targetAudience) {
        this.targetAudience = targetAudience;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setCatalogOrder(int catalogOrder) {
        this.catalogOrder = catalogOrder;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public void setTag(String tag) {
        this.tag = tag;
    }

    public void setShowInCatalog(boolean showInCatalog) {
        this.showInCatalog = showInCatalog;
    }

    public void setReservable(boolean isReservable) {
        this.isReservable = isReservable;
    }

    public void updateActivity(String name, String description, int duration, boolean active,
                               String topic, Integer minAge, Integer maxAge,
                               Integer maxCapacity, String location, String targetAudience,
                               String status, Integer catalogOrder, String color, String tag,
                               Boolean showInCatalog, Boolean isReservable) {
        if (name != null && !name.isBlank()) {
            this.name = name;
        }
        if (description != null && !description.isBlank()) {
            this.description = description;
        }
        if (duration > 0) {
            this.duration = duration;
        }
        if (topic != null && !topic.isBlank()) {
            this.topic = topic;
        }
        this.minAge = minAge;
        this.maxAge = maxAge;
        this.active = active;
        this.maxCapacity = maxCapacity;
        this.location = location;
        this.targetAudience = targetAudience;
        if (status != null && !status.isBlank()) {
            this.status = status;
        }
        if (catalogOrder != null) {
            this.catalogOrder = catalogOrder;
        }
        this.color = color;
        this.tag = tag;
        if (showInCatalog != null) {
            this.showInCatalog = showInCatalog;
        }
        if (isReservable != null) {
            this.isReservable = isReservable;
        }
        this.updatedAt = Instant.now();
    }

    public void updateActivity(String name, String description, int duration, boolean active, String topic, Integer minAge, Integer maxAge) {
        updateActivity(name, description, duration, active, topic, minAge, maxAge,
                this.maxCapacity, this.location, this.targetAudience, this.status,
                this.catalogOrder, this.color, this.tag, this.showInCatalog, this.isReservable);
    }
}
