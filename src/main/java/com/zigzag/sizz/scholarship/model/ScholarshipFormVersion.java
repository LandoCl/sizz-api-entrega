package com.zigzag.sizz.scholarship.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "scholarship_form_version", uniqueConstraints =
        @UniqueConstraint(name = "scholarship_form_version_number_uk", columnNames = {"form_id", "version_number"}))
public class ScholarshipFormVersion {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "form_id", nullable = false)
    private ScholarshipDynamicForm form;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "version", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ScholarshipFormField> fields = new ArrayList<>();

    protected ScholarshipFormVersion() {}

    public ScholarshipFormVersion(ScholarshipDynamicForm form, int versionNumber, Instant createdAt) {
        this.id = UuidV7.generate();
        this.form = form;
        this.versionNumber = versionNumber;
        this.createdAt = createdAt;
    }

    public void addField(ScholarshipFormField field) { fields.add(field); }
    public UUID getId() { return id; }
    public ScholarshipDynamicForm getForm() { return form; }
    public int getVersionNumber() { return versionNumber; }
    public Instant getCreatedAt() { return createdAt; }
    public List<ScholarshipFormField> getFields() { return List.copyOf(fields); }
}
