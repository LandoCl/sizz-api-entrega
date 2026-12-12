package com.zigzag.sizz.ticketboot.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.zigzag.sizz.ticketboot.model.TicketbootShift;

import jakarta.persistence.LockModeType;

public interface TicketbootShiftRepository extends JpaRepository<TicketbootShift, UUID> {

    Optional<TicketbootShift> findFirstByCashier_IdAndStatusOrderByOpenedAtDesc(UUID cashierId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<TicketbootShift> findFirstByCashier_IdAndStatusAndIdIsNotNullOrderByOpenedAtDesc(
            UUID cashierId, String status);

    boolean existsByCashier_IdAndStatus(UUID cashierId, String status);

    Optional<TicketbootShift> findByIdAndCashier_Id(UUID shiftId, UUID cashierId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<TicketbootShift> findFirstByIdAndCashier_Id(UUID shiftId, UUID cashierId);
}
