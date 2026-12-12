package com.zigzag.sizz.ticketboot.model;

import java.util.UUID;

import com.zigzag.sizz.catalog.model.Tariff;
import com.zigzag.sizz.catalog.model.VisitorType;
import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "sale_item")
public class SaleItem {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tariff_id", nullable = false)
    private Tariff tariff;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visitor_type_id")
    private VisitorType visitorType;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false)
    private int unitPrice;

    @Column(name = "subtotal", nullable = false)
    private int subtotal;

    protected SaleItem() {
    }

    public SaleItem(Sale sale, Tariff tariff, VisitorType visitorType, int quantity,
                    int unitPrice, int subtotal) {
        this.id = UuidV7.generate();
        this.sale = sale;
        this.tariff = tariff;
        this.visitorType = visitorType;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.subtotal = subtotal;
    }

    // Getters
    public UUID getId() { return id; }
    public Sale getSale() { return sale; }
    public Tariff getTariff() { return tariff; }
    public VisitorType getVisitorType() { return visitorType; }
    public int getQuantity() { return quantity; }
    public int getUnitPrice() { return unitPrice; }
    public int getSubtotal() { return subtotal; }

    // Setters
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public void setUnitPrice(int unitPrice) { this.unitPrice = unitPrice; }
    public void setSubtotal(int subtotal) { this.subtotal = subtotal; }
}