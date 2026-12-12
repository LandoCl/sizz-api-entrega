package com.zigzag.sizz.ticketboot.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.zigzag.sizz.ticketboot.model.TicketbootSale;

import jakarta.persistence.LockModeType;

public interface TicketbootSaleRepository extends JpaRepository<TicketbootSale, UUID> {

    List<TicketbootSale> findByShift_IdAndStatus(UUID shiftId, String status);

    List<TicketbootSale> findByShift_IdOrderByCreatedAtAscFolioAsc(UUID shiftId);

    List<TicketbootSale> findAllByOrderByCreatedAtDesc();

    List<TicketbootSale> findByCashier_IdOrderByCreatedAtDesc(UUID cashierId);

    Optional<TicketbootSale> findFirstByParticipantIdAndStatus(UUID participantId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<TicketbootSale> findFirstByFolio(String folio);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<TicketbootSale> findFirstByFolioAndCashier_Id(String folio, UUID cashierId);
}
