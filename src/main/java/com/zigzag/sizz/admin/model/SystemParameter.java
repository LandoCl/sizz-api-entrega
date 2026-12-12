package com.zigzag.sizz.admin.model;

import com.zigzag.sizz.user.model.User;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "system_parameter")
public class SystemParameter {
    @Id
    private UUID id;
    @Column(name = "param_key", nullable = false, unique = true, length = 100)
    private String paramKey;
    @Column(name = "param_value", nullable = false, length = 1000)
    private String paramValue;
    @Column(name = "description", length = 500)
    private String description;
    @ManyToOne
    @JoinColumn(name = "updated_by")
    private User updatedBy;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SystemParameter() {}

    public SystemParameter(String paramKey, String paramValue, String description, User updatedBy, Instant updatedAt) {
        this.id = UUID.randomUUID();
        this.paramKey = paramKey;
        this.paramValue = paramValue;
        this.description = description;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getParamKey() {
        return paramKey;
    }

    public String getParamValue() {
        return paramValue;
    }

    public String getDescription() {
        return description;
    }

    public User getUpdatedBy() {
        return updatedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setParamKey(String paramKey) {
        this.paramKey = paramKey;
    }

    public void setParamValue(String paramValue) {
        this.paramValue = paramValue;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setUpdatedBy(User updatedBy) {
        this.updatedBy = updatedBy;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
