package com.zigzag.sizz.reservations.model;

import com.zigzag.sizz.common.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reservation_form_version")
public class ReservationFormVersion {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "form_id", nullable = false)
    private ReservationForm form;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(name = "schema_json", nullable = false, columnDefinition = "text")
    private String schemaJson;

    @Column(name = "published", nullable = false)
    private boolean published;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    protected ReservationFormVersion() {
    }

    public ReservationFormVersion(ReservationForm form, int versionNumber, String schemaJson) {
        this.id = UuidV7.generate();
        this.form = form;
        this.versionNumber = versionNumber;
        this.schemaJson = schemaJson;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public ReservationForm getForm() { return form; }
    public int getVersionNumber() { return versionNumber; }
    public String getSchemaJson() { return schemaJson; }
    public boolean isPublished() { return published; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPublishedAt() { return publishedAt; }

    public void updateDraft(String schemaJson) {
        if (published) throw new IllegalStateException("No se puede editar una versión publicada");
        this.schemaJson = schemaJson;
    }

    public void publish() {
        if (!published) {
            this.published = true;
            this.publishedAt = Instant.now();
        }
    }
}