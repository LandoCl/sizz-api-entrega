package com.zigzag.sizz.scholarship.model;

import java.time.Instant;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

import com.zigzag.sizz.user.model.User;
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
@Table(name = "scholarship_application")
public class ScholarshipApplication {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "student_id", nullable = false) private User student;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "call_id", nullable = false) private ScholarshipCall call;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "period_id", nullable = false) private ScholarshipPeriod period;
    @Enumerated(EnumType.STRING) @Column(name = "application_type", nullable = false, length = 20) private ApplicationType applicationType;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "form_version_id", nullable = false) private ScholarshipFormVersion formVersion;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private ApplicationStatus status;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "submitted_at") private Instant submittedAt;

    protected ScholarshipApplication() {}
    public ScholarshipApplication(User student, ScholarshipCall call, ApplicationType type, ScholarshipFormVersion formVersion) {
        this.id = UuidV7.generate(); this.student = student; this.call = call; this.period = call.getPeriod();
        this.applicationType = type; this.formVersion = formVersion; this.status = ApplicationStatus.DRAFT; this.createdAt = Instant.now();
    }
    public void submit() { this.status = ApplicationStatus.SUBMITTED; if (submittedAt == null) submittedAt = Instant.now(); }
    public void updateReviewStatus(ApplicationStatus status) { this.status = status; }
    public UUID getId() { return id; }
    public User getStudent() { return student; }
    public ScholarshipCall getCall() { return call; }
    public ScholarshipPeriod getPeriod() { return period; }
    public ApplicationType getApplicationType() { return applicationType; }
    public ScholarshipFormVersion getFormVersion() { return formVersion; }
    public ApplicationStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSubmittedAt() { return submittedAt; }
}
