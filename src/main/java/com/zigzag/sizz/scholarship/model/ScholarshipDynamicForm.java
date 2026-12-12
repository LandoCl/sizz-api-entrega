package com.zigzag.sizz.scholarship.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

import com.zigzag.sizz.user.model.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "scholarship_form")
public class ScholarshipDynamicForm {
    @Id
    private UUID id;

    @Column(nullable = false, length = 160)
    private String name;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FormPurpose purpose;

    @Column(nullable = false)
    private boolean active = true;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "form", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ScholarshipFormVersion> versions = new ArrayList<>();

    protected ScholarshipDynamicForm() {}

    public ScholarshipDynamicForm(String name, FormPurpose purpose, User createdBy, Instant createdAt) {
        this.id = UuidV7.generate();
        this.name = name.trim();
        this.purpose = purpose;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public void addVersion(ScholarshipFormVersion version) { versions.add(version); }
    public UUID getId() { return id; }
    public String getName() { return name; }
    public FormPurpose getPurpose() { return purpose; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public List<ScholarshipFormVersion> getVersions() { return List.copyOf(versions); }
}
