package com.zigzag.sizz.ticketboot.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.zigzag.sizz.ticketboot.model.TicketbootRefund;

public interface TicketbootRefundRepository extends JpaRepository<TicketbootRefund, UUID> {

    Optional<TicketbootRefund> findBySale_Id(UUID saleId);

    List<TicketbootRefund> findBySale_IdIn(List<UUID> saleIds);

    List<TicketbootRefund> findByShift_Id(UUID shiftId);

    boolean existsBySale_Id(UUID saleId);
}
