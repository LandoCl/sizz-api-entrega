package com.zigzag.sizz.reservations.repository;

import com.zigzag.sizz.reservations.model.ReservationFormVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReservationFormVersionRepository extends JpaRepository<ReservationFormVersion, UUID> {
    List<ReservationFormVersion> findByFormIdOrderByVersionNumberDesc(UUID formId);
    Optional<ReservationFormVersion> findFirstByFormIdAndPublishedTrueOrderByVersionNumberDesc(UUID formId);
}