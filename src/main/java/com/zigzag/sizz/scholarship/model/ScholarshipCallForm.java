package com.zigzag.sizz.scholarship.model;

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
@Table(name = "scholarship_call_form")
public class ScholarshipCallForm {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "call_id", nullable = false)
    private ScholarshipCall call;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "form_version_id", nullable = false)
    private ScholarshipFormVersion formVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "application_type", length = 20)
    private ApplicationType applicationType;

    protected ScholarshipCallForm() {}

    public ScholarshipCallForm(ScholarshipCall call, ScholarshipFormVersion formVersion, ApplicationType applicationType) {
        this.id = UuidV7.generate();
        this.call = call;
        this.formVersion = formVersion;
        this.applicationType = applicationType;
    }

    public UUID getId() { return id; }
    public ScholarshipCall getCall() { return call; }
    public ScholarshipFormVersion getFormVersion() { return formVersion; }
    public ApplicationType getApplicationType() { return applicationType; }
}
