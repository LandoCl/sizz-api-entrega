package com.zigzag.sizz.scholarship.model;

import java.time.Instant;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

import com.zigzag.sizz.user.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "scholarship_training_attendance", uniqueConstraints =
        @UniqueConstraint(name = "scholarship_training_attendance_once_uk", columnNames = {"session_id", "student_id"}))
public class ScholarshipTrainingAttendance {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "session_id", nullable = false) private ScholarshipTrainingSession session;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "student_id", nullable = false) private User student;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "marked_by", nullable = false) private User markedBy;
    @Column(name = "marked_at", nullable = false) private Instant markedAt;
    protected ScholarshipTrainingAttendance() {}
    public ScholarshipTrainingAttendance(ScholarshipTrainingSession session, User student, User markedBy) {
        this.id = UuidV7.generate(); this.session = session; this.student = student; this.markedBy = markedBy; this.markedAt = Instant.now();
    }
    public UUID getId() { return id; }
    public ScholarshipTrainingSession getSession() { return session; }
    public User getStudent() { return student; }
    public User getMarkedBy() { return markedBy; }
    public Instant getMarkedAt() { return markedAt; }
}
