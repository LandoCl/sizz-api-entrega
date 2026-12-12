package com.zigzag.sizz.reservations.model;

import com.zigzag.sizz.catalog.model.VisitorType;
import com.zigzag.sizz.common.UuidV7;
import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "reservation_detail")
public class ReservationDetail {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reservation_id", nullable = false)
    private Reservation reservation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visitor_type_id", nullable = false)
    private VisitorType visitorType;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    protected ReservationDetail() {
    }

    public ReservationDetail(Reservation reservation, VisitorType visitorType, Integer quantity) {
        this.id = UuidV7.generate();
        this.reservation = reservation;
        this.visitorType = visitorType;
        this.quantity = quantity;
    }

    public UUID getId() {
        return id;
    }

    public Reservation getReservation() {
        return reservation;
    }

    public VisitorType getVisitorType() {
        return visitorType;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setReservation(Reservation reservation) {
        this.reservation = reservation;
    }

    public void setVisitorType(VisitorType visitorType) {
        this.visitorType = visitorType;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }
}