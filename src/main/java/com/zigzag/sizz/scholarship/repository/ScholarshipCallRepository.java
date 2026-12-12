package com.zigzag.sizz.scholarship.repository;

import java.util.Optional;
import java.util.List;
import java.util.UUID;
import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.zigzag.sizz.scholarship.model.ScholarshipCall;
import com.zigzag.sizz.scholarship.model.CallStatus;
import jakarta.persistence.LockModeType;

public interface ScholarshipCallRepository extends JpaRepository<ScholarshipCall, UUID> {
    List<ScholarshipCall> findAllByStatusAndOpensOnLessThanEqualAndClosesOnGreaterThanEqual(CallStatus status, LocalDate opensOn, LocalDate closesOn);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ScholarshipCall c where c.id = :id")
    Optional<ScholarshipCall> findByIdForUpdate(@Param("id") UUID id);
}
