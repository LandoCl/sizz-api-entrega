package com.zigzag.sizz.reservations.repository;

import com.zigzag.sizz.reservations.model.ReservationForm;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReservationFormRepository extends JpaRepository<ReservationForm, UUID> {
    List<ReservationForm> findAllByOrderByUpdatedAtDesc();
    List<ReservationForm> findByActivityIdAndActiveTrue(UUID activityId);
    List<ReservationForm> findByActiveTrueAndActivityIdIsNull();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM ReservationForm f WHERE f.id = :id")
    Optional<ReservationForm> findByIdForUpdate(@Param("id") UUID id);
}