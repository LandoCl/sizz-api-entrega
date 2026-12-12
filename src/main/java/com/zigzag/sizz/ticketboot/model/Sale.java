package com.zigzag.sizz.ticketboot.model;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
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


@Entity
@Table(name="sale")  
public class Sale {
    @Id 
    private UUID id;
    @Column(name="folio",nullable=false, unique=true,length=25)
    private String folio;

    @ManyToOne(fetch= FetchType.LAZY)
    @JoinColumn(name="shift_id",nullable=false)
    private Shift shift;

    @ManyToOne (fetch= FetchType.LAZY)
    @JoinColumn(name="cashier_id",nullable=false)
    private User cashier;

    @Column(name="visitor_name",length=300)
    private String visitorName;
    @Column (name="visitor_email",length=320)
    private String visitorEmail;
    @Column (name="visit_date",nullable=false)
    private LocalDate visitDate;
    //@ManyToOne(fetch= FetchType.LAZY)
    //@JoinColumn (name="time_slot_id")
    //private TimeSlot timeSlot;
  
    @Column(name="payment_method",nullable = false, length = 20)
    private String paymentMethod;
    @Column(name="cash_amount",nullable = false)
    private int cashAmount;
    @Column (name="card_amount",nullable = false)
    private int cardAmount;
    @Column(name="total",nullable = false)
    private int total;
    @Column(name="status",nullable = false, length = 20)
    private String status;
    @Column(name="cancel_reason", length = 500)
    private String cancelReason;
    @Column (name="cancelled_at")
    private Instant cancelledAt;

    @ManyToOne (fetch= FetchType.LAZY)
    @JoinColumn(name="cancelled_by")
    private User cancelledBy;
    @Column(name="created_at",nullable = false, updatable = false)
    private Instant createdAt;

    protected Sale() {
    }
    public Sale(String folio, Shift shift, User cashier, String visitorName, String visitorEmail,
                LocalDate visitDate, String paymentMethod, int cashAmount, int cardAmount,
                int total, Instant createdAt/*,TimeSlot timeSlot*/) {
        this.id = UuidV7.generate();
        this.folio = folio;
        this.shift = shift;
        this.cashier = cashier;
        this.visitorName = visitorName;
        this.visitorEmail = visitorEmail;
        this.visitDate = visitDate;
        this.paymentMethod = paymentMethod;
        this.cashAmount = cashAmount;
        this.cardAmount = cardAmount;
        this.total = total;
        this.status = "COMPLETED";
        //this.timeSlot = timeSlot;
        this.createdAt = createdAt;
    }

    //Método para cancelar la venta
    public void cancelSale(String cancelReason, User cancelledBy, Instant cancelledAt) {
        this.status = "CANCELLED";
        this.cancelReason = cancelReason;
        this.cancelledBy = cancelledBy;
        this.cancelledAt = cancelledAt;
    }
    
    // Getters and Setters
    public UUID getId() {
        return id;
    }       
    public String getFolio() {
        return folio;
    }
    public Shift getShift() {
        return shift;
    }
    public User getCashier() {
        return cashier;
    }
    public String getVisitorName() {
        return visitorName;
    }
    public String getVisitorEmail() {
        return visitorEmail;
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
    public String getCancelReason() {
        return cancelReason;
    }
    public Instant getCancelledAt() {
        return cancelledAt;
    }
    public User getCancelledBy() {
        return cancelledBy;
    }
    public Instant getCreatedAt() {
        return createdAt;
    }

    //Método para cancelar venta
    public void cancel(String reason, User by, Instant at) {
    this.status = "CANCELLED";
    this.cancelReason = reason;
    this.cancelledBy = by;
    this.cancelledAt = at;
    }
    // Setters

    public void setVisitorName(String visitorName){
    this.visitorName = visitorName;
    }

    public void setVisitorEmail(String visitorEmail) {
    this.visitorEmail = visitorEmail;
    }
    public void setVisitDate(LocalDate visitDate) {
    this.visitDate = visitDate;
    }
    /*public void setTimeSlot(TimeSlot timeSlot) {
    this.timeSlot = timeSlot;
    }*/
    public void setPaymentMethod(String paymentMethod) {
    this.paymentMethod = paymentMethod;
    }
    public void setStatus(String status) {
    this.status = status;
    }
    public void setCashAmount(int cashAmount) {
    this.cashAmount = cashAmount;
    }

    public void setCardAmount(int cardAmount) {
    this.cardAmount = cardAmount;
    }
    public void setTotal(int total) {
    this.total = total;
    }
    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}