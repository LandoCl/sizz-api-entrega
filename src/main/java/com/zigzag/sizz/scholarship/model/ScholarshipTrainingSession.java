package com.zigzag.sizz.scholarship.model;

import java.math.BigDecimal;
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
@Table(name = "scholarship_training_session", uniqueConstraints =
        @UniqueConstraint(name = "scholarship_training_session_name_uk", columnNames = {"call_id", "name"}))
public class ScholarshipTrainingSession {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "call_id", nullable = false) private ScholarshipCall call;
    @Column(nullable = false, length = 160) private String name;
    @Column(nullable = false, precision = 6, scale = 3) private BigDecimal weight;
    protected ScholarshipTrainingSession() {}
    public ScholarshipTrainingSession(ScholarshipCall call, String name, BigDecimal weight) {
        this.id = UuidV7.generate(); this.call = call; this.name = name.trim(); this.weight = weight;
    }
    public void update(String name, BigDecimal weight) { this.name = name.trim(); this.weight = weight; }
    public UUID getId() { return id; }
    public ScholarshipCall getCall() { return call; }
    public String getName() { return name; }
    public BigDecimal getWeight() { return weight; }
}
