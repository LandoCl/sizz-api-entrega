package com.zigzag.sizz.ticketboot.model;

import java.util.UUID;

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
public class TicketbootSaleItem {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    private TicketbootSale sale;

    @Column(name = "tariff_id", nullable = false)
    private UUID tariffId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visitor_type_id")
    private VisitorType visitorType;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false)
    private int unitPrice;

    @Column(name = "subtotal", nullable = false)
    private int subtotal;

    protected TicketbootSaleItem() {
    }

    public TicketbootSaleItem(
            TicketbootSale sale,
            UUID tariffId,
            VisitorType visitorType,
            int quantity,
            int unitPrice) {
        this.id = UuidV7.generate();
        this.sale = sale;
        this.tariffId = tariffId;
        this.visitorType = visitorType;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.subtotal = Math.multiplyExact(unitPrice, quantity);
    }

    public UUID getId() {
        return id;
    }

    public TicketbootSale getSale() {
        return sale;
    }

    public VisitorType getVisitorType() {
        return visitorType;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getSubtotal() {
        return subtotal;
    }
}
