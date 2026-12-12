package com.zigzag.sizz.reservations.repository;

import com.zigzag.sizz.reservations.model.Reservation;
import com.zigzag.sizz.reservations.model.ReservationHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ReservationHistoryRepository extends JpaRepository<ReservationHistory, UUID> {
    List<ReservationHistory> findByReservationOrderByCreatedAtDesc(Reservation reservation);
    List<ReservationHistory> findByReservationIdOrderByCreatedAtDesc(UUID reservationId);
}
