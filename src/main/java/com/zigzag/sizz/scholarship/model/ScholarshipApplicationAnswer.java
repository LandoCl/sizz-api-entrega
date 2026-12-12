package com.zigzag.sizz.scholarship.model;

import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "scholarship_application_answer")
public class ScholarshipApplicationAnswer {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "application_id", nullable = false) private ScholarshipApplication application;
    @Column(name = "field_key", nullable = false, length = 64) private String fieldKey;
    @Column(name = "answer_json", nullable = false, columnDefinition = "TEXT") private String answerJson;
    protected ScholarshipApplicationAnswer() {}
    public ScholarshipApplicationAnswer(ScholarshipApplication application, String fieldKey, String answerJson) {
        this.id = UuidV7.generate(); this.application = application; this.fieldKey = fieldKey; this.answerJson = answerJson;
    }
    public UUID getId() { return id; }
    public String getFieldKey() { return fieldKey; }
    public String getAnswerJson() { return answerJson; }
}
