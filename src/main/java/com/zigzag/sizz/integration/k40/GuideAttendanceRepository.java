package com.zigzag.sizz.integration.k40;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface GuideAttendanceRepository extends JpaRepository<GuideAttendance, UUID> {
    @Query("select a.grant.id from GuideAttendance a where a.id = ?1")
    Optional<UUID> findGrantIdById(UUID attendanceId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from GuideAttendance a where a.grant.id = :grantId and a.workDate = :date")
    Optional<GuideAttendance> findForUpdate(@Param("grantId") UUID grantId, @Param("date") LocalDate date);
    List<GuideAttendance> findAllByGrantIdOrderByWorkDate(UUID grantId);
    List<GuideAttendance> findAllByGrantIdAndWorkDateBetween(UUID grantId, LocalDate from, LocalDate to);
}
