package com.zigzag.sizz.ticketboot.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.zigzag.sizz.ticketboot.model.Shift;
import com.zigzag.sizz.user.model.User;

public interface ShiftRepository extends JpaRepository<Shift, UUID> {

    // Turno abierto de un cajero (para validar que no abra dos)
    Optional<Shift> findByUserAndStatus(User user, String status);
    boolean existsByUserAndStatus(User user, String status);


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Shift s where s.id = :id")
    Optional<Shift> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Shift s where s.user = :user and s.status = :status")
    Optional<Shift> findByUserAndStatusForUpdate(@Param("user") User user, @Param("status") String status);

    
    // Historial de turnos de un cajero, el más reciente primero
    List<Shift> findByUserOrderByOpenedAtDesc(User user);

    // Turnos en un rango de fechas (corte de caja)
    List<Shift> findByOpenedAtBetween(Instant from, Instant to);

    
}