package com.zigzag.sizz.reservations.repository;

import com.zigzag.sizz.reservations.model.Reservation;
import com.zigzag.sizz.reservations.model.ReservationDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ReservationDetailRepository extends JpaRepository<ReservationDetail, UUID> {
    List<ReservationDetail> findByReservation(Reservation reservation);
    List<ReservationDetail> findByReservationId(UUID reservationId);
    void deleteByReservation(Reservation reservation);
}
