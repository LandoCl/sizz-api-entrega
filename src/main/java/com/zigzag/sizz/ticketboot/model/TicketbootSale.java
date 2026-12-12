package com.zigzag.sizz.ticketboot.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.common.UuidV7;
import com.zigzag.sizz.user.model.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "sale")
public class TicketbootSale {

    @Id
    private UUID id;

    @Column(name = "folio", nullable = false, length = 25)
    private String folio;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shift_id", nullable = false)
    private TicketbootShift shift;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cashier_id")
    private User cashier;

    @Column(name = "visitor_name", length = 300)
    private String visitorName;

    @Column(name = "visitor_email", length = 320)
    private String visitorEmail;

    @Column(name = "visit_date")
    private LocalDate visitDate;

    @Column(name = "time_slot_id")
    private UUID timeSlotId;

    @Column(name = "payment_method", nullable = false, length = 20)
    private String paymentMethod;

    @Column(name = "cash_amount", nullable = false)
    private int cashAmount;

    @Column(name = "card_amount", nullable = false)
    private int cardAmount;

    @Column(name = "total", nullable = false)
    private int total;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancelled_by")
    private UUID cancelledBy;

    // Solo cuando la venta es el pago de una inscripción a evento
    @Column(name = "participant_id")
    private UUID participantId;

    @Column(name = "created_at", nullable = false,
            columnDefinition = "timestamp with time zone default current_timestamp")
    private Instant createdAt;

    @OneToMany(mappedBy = "sale")
    private List<TicketbootSaleItem> items = new ArrayList<>();

    protected TicketbootSale() {
    }

    public TicketbootSale(
            String folio,
            TicketbootShift shift,
            User cashier,
            LocalDate visitDate,
            String paymentMethod,
            int cashAmount,
            int cardAmount,
            int total,
            String status) {
        this.id = UuidV7.generate();
        this.folio = folio;
        this.shift = shift;
        this.cashier = cashier;
        this.visitDate = visitDate;
        this.paymentMethod = paymentMethod;
        this.cashAmount = cashAmount;
        this.cardAmount = cardAmount;
        this.total = total;
        this.status = status;
    }

    @PrePersist
    private void prepareTimestamps() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public String getFolio() {
        return folio;
    }

    public TicketbootShift getShift() {
        return shift;
    }

    public User getCashier() {
        return cashier;
    }

    public LocalDate getVisitDate() {
        return visitDate;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public int getCashAmount() {
        return cashAmount;
    }

    public int getCardAmount() {
        return cardAmount;
    }

    public int getTotal() {
        return total;
    }

    public String getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void linkParticipant(UUID participantId) {
        this.participantId = participantId;
    }

    public void cancel(User cancelledBy, String reason) {
        this.status = "CANCELLED";
        this.cancelledAt = Instant.now();
        this.cancelledBy = cancelledBy.getId();
        this.cancelReason = reason;
    }
}
