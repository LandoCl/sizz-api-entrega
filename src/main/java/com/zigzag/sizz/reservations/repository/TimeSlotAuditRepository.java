package com.zigzag.sizz.reservations.repository;

import com.zigzag.sizz.reservations.model.TimeSlotAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface TimeSlotAuditRepository extends JpaRepository<TimeSlotAudit, UUID> {
    @Query("SELECT a FROM TimeSlotAudit a WHERE a.timeSlot.id = :timeSlotId ORDER BY a.createdAt DESC")
    List<TimeSlotAudit> findByTimeSlotIdOrderByCreatedAtDesc(@Param("timeSlotId") UUID timeSlotId);
}
