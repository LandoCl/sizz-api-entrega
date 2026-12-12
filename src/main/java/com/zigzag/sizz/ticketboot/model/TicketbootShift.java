package com.zigzag.sizz.ticketboot.model;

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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "shift")
public class TicketbootShift {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cashier_id")
    private User cashier;

    @Column(name = "opened_at", nullable = false)
    private Instant openedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "opening_amount", nullable = false)
    private int openingAmount;

    @Column(name = "closing_amount")
    private Integer closingAmount;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "closing_notes", length = 500)
    private String closingNotes;

    @Column(name = "created_at", nullable = false,
            columnDefinition = "timestamp with time zone default current_timestamp")
    private Instant createdAt;

    protected TicketbootShift() {
    }

    public TicketbootShift(User cashier, int openingAmount, String notes) {
        this.id = UuidV7.generate();
        this.cashier = cashier;
        this.openingAmount = openingAmount;
        this.notes = notes;
        this.status = "OPEN";
    }

    @PrePersist
    private void prepareTimestamps() {
        Instant now = Instant.now();
        if (openedAt == null) {
            openedAt = now;
        }
        if (createdAt == null) {
            createdAt = now;
        }
    }

    public UUID getId() {
        return id;
    }

    public User getCashier() {
        return cashier;
    }

    public Instant getOpenedAt() {
        return openedAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public int getOpeningAmount() {
        return openingAmount;
    }

    public Integer getClosingAmount() {
        return closingAmount;
    }

    public String getStatus() {
        return status;
    }

    public String getNotes() {
        return notes;
    }

    public String getClosingNotes() {
        return closingNotes;
    }

    public void close(Instant closedAt, int closingAmount, String closingNotes) {
        this.status = "CLOSED";
        this.closedAt = closedAt;
        this.closingAmount = closingAmount;
        this.closingNotes = closingNotes;
    }
}
