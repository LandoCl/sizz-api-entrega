package com.zigzag.sizz.reservations.repository;

import com.zigzag.sizz.reservations.model.Reservation;
import com.zigzag.sizz.reservations.model.ReservationNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;
import java.time.Instant;
import java.util.Set;

@Repository
public interface ReservationNotificationRepository extends JpaRepository<ReservationNotification, UUID> {
    List<ReservationNotification> findBySendStatus(String sendStatus);
    List<ReservationNotification> findByReservation(Reservation reservation);
    List<ReservationNotification> findByReservationId(UUID reservationId);
    List<ReservationNotification> findByReservationIdOrderByCreatedAtDesc(UUID reservationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT n FROM ReservationNotification n WHERE n.id = :id")
    java.util.Optional<ReservationNotification> findByIdForUpdate(@Param("id") UUID id);

    @Query("SELECT n.id FROM ReservationNotification n WHERE n.sendStatus IN :statuses AND n.availableAt <= :now AND n.attempts < 5 ORDER BY n.availableAt")
    List<UUID> findReadyForRetry(@Param("statuses") Set<String> statuses, @Param("now") Instant now, Pageable pageable);
}
