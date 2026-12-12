package com.zigzag.sizz.scholarship.model;

import java.time.Instant;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "scholarship_application_file")
public class ScholarshipApplicationFile {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "application_id", nullable = false) private ScholarshipApplication application;
    @Column(name = "field_key", nullable = false, length = 64) private String fieldKey;
    @Column(name = "storage_key", nullable = false, length = 200, unique = true) private String storageKey;
    @Column(name = "original_name", nullable = false, length = 255) private String originalName;
    @Column(name = "media_type", nullable = false, length = 100) private String mediaType;
    @Column(name = "size_bytes", nullable = false) private long sizeBytes;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private ApplicationFileStatus status = ApplicationFileStatus.PENDING;
    @Column(name = "review_comment", length = 1000) private String reviewComment;
    @Column(name = "uploaded_at", nullable = false) private Instant uploadedAt = Instant.now();
    protected ScholarshipApplicationFile() {}
    public ScholarshipApplicationFile(ScholarshipApplication application, String fieldKey, String storageKey,
                                      String originalName, String mediaType, long sizeBytes) {
        this.id = UuidV7.generate(); this.application = application; this.fieldKey = fieldKey; this.storageKey = storageKey;
        this.originalName = originalName; this.mediaType = mediaType; this.sizeBytes = sizeBytes;
    }
    public void review(ApplicationFileStatus status, String comment) { this.status = status; this.reviewComment = comment; }
    public UUID getId() { return id; }
    public ScholarshipApplication getApplication() { return application; }
    public String getFieldKey() { return fieldKey; }
    public String getStorageKey() { return storageKey; }
    public String getOriginalName() { return originalName; }
    public String getMediaType() { return mediaType; }
    public long getSizeBytes() { return sizeBytes; }
    public ApplicationFileStatus getStatus() { return status; }
    public String getReviewComment() { return reviewComment; }
    public Instant getUploadedAt() { return uploadedAt; }
}
