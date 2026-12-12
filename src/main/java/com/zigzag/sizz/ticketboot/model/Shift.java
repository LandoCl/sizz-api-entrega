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
import jakarta.persistence.Table;

@Entity 
@Table (name = "shift")
public class Shift{
    @Id 
    private UUID id;
    @ManyToOne (fetch = FetchType.LAZY)
    @JoinColumn(name="cashier_id", nullable = false)
    private User user;
    @Column (name="opened_at", nullable = false)
    private Instant openedAt;
    @Column (name="closed_at")
    private Instant closedAt;
    @Column(name = "opening_amount", nullable = false)
    private int openingAmount;
    @Column(name = "closing_amount")
    private Integer closingAmount;
    @Column (name="status", nullable = false, length=20)
    private String status;
    @Column (name="notes", length=500)
    private String note;
    @Column (name="created_at", nullable = false)
    private Instant createdAt;

protected Shift() {
    }
   public Shift(User user, Instant openedAt, Instant closedAt, int openingAmount, Integer closingAmount,
    String status, String note, Instant createdAt) {
        this.id = UuidV7.generate();
        this.user = user;
        this.openedAt = openedAt;
        this.closedAt = closedAt;
        this.openingAmount = openingAmount;
        this.closingAmount = closingAmount;
        this.status = status;
        this.note = note;
        this.createdAt = createdAt;
    }
   
   //Getters and setters

   //Getters
    public UUID getId() {
        return id;
    }
    public User getUser() {
        return user;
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
    public String getNote() {
        return note;
    }
    public Instant getCreatedAt() {
        return createdAt;
    }

    //Método para cerrar el turno
    public void close(int closingAmount, String note, Instant at) {
    this.status = "CLOSED";
    this.closingAmount = closingAmount;
    this.closedAt = at;
    this.note = note;
    }
    //Setters
   public void setUser(User user){
    this.user = user;
   }
   public void setOpenedAt(Instant openedAt){
    this.openedAt = openedAt;
   }
   public void setClosedAt(Instant closedAt){
    this.closedAt = closedAt;
   }
   public void setOpeningAmount(int openingAmount){
    this.openingAmount = openingAmount;
   }
    public void setClosingAmount(Integer closingAmount){
     this.closingAmount = closingAmount;
    }
    public void setStatus(String status){
     this.status = status;
    }
    public void setNote(String note){
        this.note=note;
    }
    public void setCreatedAt(Instant createdAt){
        this.createdAt=createdAt;
    }

}
