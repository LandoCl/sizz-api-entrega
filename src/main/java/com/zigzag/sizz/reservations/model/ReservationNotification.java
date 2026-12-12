package com.zigzag.sizz.reservations.model;

import com.zigzag.sizz.common.UuidV7;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reservation_notification")
public class ReservationNotification {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reservation_id", nullable = false)
    private Reservation reservation;

    @Column(name = "type", nullable = false, length = 30)
    private String type;

    @Column(name = "channel", nullable = false, length = 20)
    private String channel;

    @Column(name = "send_status", nullable = false, length = 20)
    private String sendStatus;

    @Column(name = "attempts", nullable = false)
    private Integer attempts;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "recipient", length = 320)
    private String recipient;

    @Column(name = "last_error", length = 1000)
    private String lastError;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Column(name = "available_at", nullable = false)
    private Instant availableAt;

    protected ReservationNotification() {
    }

    public ReservationNotification(Reservation reservation, String type, String channel, String sendStatus, Integer attempts, Instant sentAt, Instant createdAt) {
        this.id = UuidV7.generate();
        this.reservation = reservation;
        this.type = type;
        this.channel = channel != null ? channel : "EMAIL";
        this.sendStatus = sendStatus != null ? sendStatus : "PENDING";
        this.attempts = attempts != null ? attempts : 0;
        this.sentAt = sentAt;
        this.createdAt = createdAt != null ? createdAt : Instant.now();
        this.availableAt = this.createdAt;
    }

    public ReservationNotification(Reservation reservation, String type, String channel, String recipient, Instant createdAt) {
        this(reservation, type, channel, "PENDING", 0, null, createdAt);
        this.recipient = recipient;
    }

    public UUID getId() {
        return id;
    }

    public Reservation getReservation() {
        return reservation;
    }

    public String getType() {
        return type;
    }

    public String getChannel() {
        return channel;
    }

    public String getSendStatus() {
        return sendStatus;
    }

    public Integer getAttempts() {
        return attempts;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getRecipient() { return recipient; }
    public String getLastError() { return lastError; }
    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public Instant getAvailableAt() { return availableAt; }

    public void setReservation(Reservation reservation) {
        this.reservation = reservation;
    }

    public void setType(String type) {
        this.type = type;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public void setSendStatus(String sendStatus) {
        this.sendStatus = sendStatus;
    }

    public void setAttempts(Integer attempts) {
        this.attempts = attempts;
    }

    public void setSentAt(Instant sentAt) {
        this.sentAt = sentAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public void markSent(Instant attemptedAt) {
        this.sendStatus = "SENT";
        this.sentAt = attemptedAt;
        this.attempts++;
        this.lastAttemptAt = attemptedAt;
        this.lastError = null;
    }

    public void markFailed(String error, Instant attemptedAt, Instant nextAttemptAt) {
        this.sendStatus = "FAILED";
        this.attempts++;
        this.lastError = error == null ? "Error de envío" : error.substring(0, Math.min(error.length(), 1000));
        this.lastAttemptAt = attemptedAt;
        this.availableAt = nextAttemptAt;
    }

    public void retryNow() {
        if (!"FAILED".equals(sendStatus)) throw new IllegalStateException("Sólo se pueden reintentar notificaciones fallidas");
        this.sendStatus = "PENDING";
        this.availableAt = Instant.now();
    }
}
