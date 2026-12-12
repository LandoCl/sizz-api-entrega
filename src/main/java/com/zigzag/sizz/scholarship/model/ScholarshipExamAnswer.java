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
@Table(name = "scholarship_exam_answer")
public class ScholarshipExamAnswer {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "attempt_id", nullable = false) private ScholarshipExamAttempt attempt;
    @Column(name = "field_key", nullable = false, length = 64) private String fieldKey;
    @Column(name = "answer_json", nullable = false, columnDefinition = "TEXT") private String answerJson;
    protected ScholarshipExamAnswer() {}
    public ScholarshipExamAnswer(ScholarshipExamAttempt attempt, String fieldKey, String answerJson) {
        this.id = UuidV7.generate(); this.attempt = attempt; this.fieldKey = fieldKey; this.answerJson = answerJson;
    }
    public UUID getId() { return id; }
    public String getFieldKey() { return fieldKey; }
    public String getAnswerJson() { return answerJson; }
}
