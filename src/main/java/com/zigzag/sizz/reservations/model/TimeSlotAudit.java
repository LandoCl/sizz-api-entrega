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
@Table(name = "time_slot_audit")
public class TimeSlotAudit {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "time_slot_id", nullable = false)
    private TimeSlot timeSlot;

    @Column(name = "action", nullable = false, length = 30)
    private String action;

    @Column(name = "changes_json", columnDefinition = "text")
    private String changesJson;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TimeSlotAudit() {
    }

    public TimeSlotAudit(TimeSlot timeSlot, String action, String changesJson, UUID userId, String reason) {
        this.id = UuidV7.generate();
        this.timeSlot = timeSlot;
        this.action = action;
        this.changesJson = changesJson;
        this.userId = userId;
        this.reason = reason;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getTimeSlotId() { return timeSlot.getId(); }
    public String getAction() { return action; }
    public String getChangesJson() { return changesJson; }
    public UUID getUserId() { return userId; }
    public String getReason() { return reason; }
    public Instant getCreatedAt() { return createdAt; }
}