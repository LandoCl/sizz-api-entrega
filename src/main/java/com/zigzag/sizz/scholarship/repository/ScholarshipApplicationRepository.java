package com.zigzag.sizz.scholarship.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.zigzag.sizz.scholarship.model.ScholarshipApplication;
import com.zigzag.sizz.scholarship.model.ApplicationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

public interface ScholarshipApplicationRepository extends JpaRepository<ScholarshipApplication, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from ScholarshipApplication a where a.id = ?1")
    Optional<ScholarshipApplication> findByIdForUpdate(UUID id);
    boolean existsByStudentIdAndPeriodId(UUID studentId, UUID periodId);
    List<ScholarshipApplication> findAllByStudentIdOrderByCreatedAtDesc(UUID studentId);
    Optional<ScholarshipApplication> findByIdAndStudentId(UUID id, UUID studentId);
    List<ScholarshipApplication> findAllByCallIdOrderByCreatedAtAsc(UUID callId);
    boolean existsByStudentIdAndCallIdAndStatus(UUID studentId, UUID callId, ApplicationStatus status);
}
