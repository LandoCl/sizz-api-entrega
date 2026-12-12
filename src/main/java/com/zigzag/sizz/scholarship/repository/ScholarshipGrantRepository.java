package com.zigzag.sizz.scholarship.repository;

import java.util.List;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import com.zigzag.sizz.scholarship.model.ScholarshipGrant;

public interface ScholarshipGrantRepository extends JpaRepository<ScholarshipGrant, UUID> {
    @Query("select (count(g) > 0) from ScholarshipGrant g where g.student.id = :studentId and g.period.id = :periodId")
    boolean existsByStudentIdAndPeriodId(@Param("studentId") UUID studentId, @Param("periodId") UUID periodId);
    @Query("select (count(g) > 0) from ScholarshipGrant g where g.student.id = :studentId")
    boolean existsByStudentId(@Param("studentId") UUID studentId);
    @Query("select g from ScholarshipGrant g where g.call.id = :callId")
    List<ScholarshipGrant> findAllByCallId(@Param("callId") UUID callId);
    List<ScholarshipGrant> findAllByStudent_IdOrderByAwardedAtDesc(UUID studentId);
    List<ScholarshipGrant> findAllByStudent_Id(UUID studentId);
    List<ScholarshipGrant> findAllByPeriod_StartDateLessThanEqualAndPeriod_EndDateGreaterThanEqual(LocalDate date, LocalDate sameDate);
    @Query("select (count(g) > 0) from ScholarshipGrant g where g.call.id = :callId")
    boolean existsByCallId(@Param("callId") UUID callId);
    @Query("select count(g) from ScholarshipGrant g where g.call.id = :callId")
    long countByCallId(@Param("callId") UUID callId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from ScholarshipGrant g where g.id = :id")
    java.util.Optional<ScholarshipGrant> findByIdForUpdate(@Param("id") UUID id);
}
