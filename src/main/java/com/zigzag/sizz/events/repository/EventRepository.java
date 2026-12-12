package com.zigzag.sizz.events.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.zigzag.sizz.events.model.Event;
import com.zigzag.sizz.events.model.EventStatus;

import jakarta.persistence.LockModeType;

public interface EventRepository extends JpaRepository<Event, UUID> {

    @Query("""
            select e from Event e
            where e.status = :status
              and (coalesce(e.endDate, e.startDate) is null
                   or coalesce(e.endDate, e.startDate) >= :cutoff)
            order by e.startDate asc
            """)
    List<Event> findUpcomingByStatus(@Param("status") EventStatus status, @Param("cutoff") Instant cutoff);

    // Bloquea la fila del evento mientras dura la transacción: las inscripciones al
    // mismo evento se hacen de una en una
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Event e where e.id = :id")
    Optional<Event> findByIdForUpdate(@Param("id") UUID id);
}