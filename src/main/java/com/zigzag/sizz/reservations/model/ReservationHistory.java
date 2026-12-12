package com.zigzag.sizz.reservations.model;

import com.zigzag.sizz.common.UuidV7;
import com.zigzag.sizz.user.model.User;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reservation_history")
public class ReservationHistory {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reservation_id", nullable = false)
    private Reservation reservation;

    @Column(name = "previous_status", length = 30)
    private String previousStatus;

    @Column(name = "new_status", length = 30, nullable = false)
    private String newStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "action", nullable = false, length = 30)
    private String action;

    @Column(name = "changes_json", columnDefinition = "text")
    private String changesJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ReservationHistory() {
    }

    public ReservationHistory(Reservation reservation, String previousStatus, String newStatus, User user, String reason, Instant createdAt) {
        this(reservation, previousStatus, newStatus, user, reason, "STATUS_CHANGE", null, createdAt);
    }

    public ReservationHistory(Reservation reservation, String previousStatus, String newStatus, User user,
                              String reason, String action, String changesJson, Instant createdAt) {
        this.id = UuidV7.generate();
        this.reservation = reservation;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.user = user;
        this.reason = reason;
        this.action = action;
        this.changesJson = changesJson;
        this.createdAt = createdAt != null ? createdAt : Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Reservation getReservation() {
        return reservation;
    }

    public String getPreviousStatus() {
        return previousStatus;
    }

    public String getNewStatus() {
        return newStatus;
    }

    public User getUser() {
        return user;
    }

    public String getReason() {
        return reason;
    }

    public String getAction() { return action; }

    public String getChangesJson() { return changesJson; }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setReservation(Reservation reservation) {
        this.reservation = reservation;
    }

    public void setPreviousStatus(String previousStatus) {
        this.previousStatus = previousStatus;
    }

    public void setNewStatus(String newStatus) {
        this.newStatus = newStatus;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
