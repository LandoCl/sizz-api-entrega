package com.zigzag.sizz.scholarship.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "scholarship_exam_attempt", uniqueConstraints =
        @UniqueConstraint(name = "scholarship_exam_attempt_once_uk", columnNames = {"application_id", "form_version_id"}))
public class ScholarshipExamAttempt {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "application_id", nullable = false) private ScholarshipApplication application;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "form_version_id", nullable = false) private ScholarshipFormVersion formVersion;
    @Column(name = "score_percent", nullable = false, precision = 5, scale = 2) private BigDecimal scorePercent;
    @Column(name = "submitted_at", nullable = false) private Instant submittedAt;

    protected ScholarshipExamAttempt() {}
    public ScholarshipExamAttempt(ScholarshipApplication application, ScholarshipFormVersion formVersion, BigDecimal scorePercent) {
        this.id = UuidV7.generate(); this.application = application; this.formVersion = formVersion;
        this.scorePercent = scorePercent; this.submittedAt = Instant.now();
    }
    public UUID getId() { return id; }
    public ScholarshipApplication getApplication() { return application; }
    public ScholarshipFormVersion getFormVersion() { return formVersion; }
    public BigDecimal getScorePercent() { return scorePercent; }
    public Instant getSubmittedAt() { return submittedAt; }
}
