package com.zigzag.sizz.ticketboot.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.zigzag.sizz.ticketboot.model.TicketbootSaleItem;

public interface TicketbootSaleItemRepository extends JpaRepository<TicketbootSaleItem, UUID> {

    List<TicketbootSaleItem> findBySale_Shift_Id(UUID shiftId);

    List<TicketbootSaleItem> findBySale_VisitDateAndSale_Status(LocalDate visitDate, String status);

    List<TicketbootSaleItem> findBySale_Id(UUID saleId);

    List<TicketbootSaleItem> findBySale_IdIn(List<UUID> saleIds);
}
