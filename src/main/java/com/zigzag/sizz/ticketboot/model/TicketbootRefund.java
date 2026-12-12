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
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "sale_refund")
public class TicketbootRefund {

    @Id
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false, unique = true)
    private TicketbootSale sale;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shift_id", nullable = false)
    private TicketbootShift shift;

    @Column(name = "amount", nullable = false)
    private int amount;

    @Column(name = "cash_amount", nullable = false)
    private int cashAmount;

    @Column(name = "card_amount", nullable = false)
    private int cardAmount;

    @Column(name = "payment_method", nullable = false, length = 20)
    private String paymentMethod;

    @Column(name = "created_at", nullable = false,
            columnDefinition = "timestamp with time zone default current_timestamp")
    private Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "refunded_by")
    private User refundedBy;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    protected TicketbootRefund() {
    }

    public TicketbootRefund(
            TicketbootSale sale,
            TicketbootShift shift,
            int amount,
            int cashAmount,
            int cardAmount,
            String paymentMethod,
            User refundedBy,
            String reason,
            String status) {
        this.id = UuidV7.generate();
        this.sale = sale;
        this.shift = shift;
        this.amount = amount;
        this.cashAmount = cashAmount;
        this.cardAmount = cardAmount;
        this.paymentMethod = paymentMethod;
        this.refundedBy = refundedBy;
        this.reason = reason;
        this.status = status;
    }

    @PrePersist
    private void setCreatedAt() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public TicketbootSale getSale() {
        return sale;
    }

    public TicketbootShift getShift() {
        return shift;
    }

    public int getAmount() {
        return amount;
    }

    public int getCashAmount() {
        return cashAmount;
    }

    public int getCardAmount() {
        return cardAmount;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public User getRefundedBy() {
        return refundedBy;
    }

    public String getReason() {
        return reason;
    }

    public String getStatus() {
        return status;
    }
}
