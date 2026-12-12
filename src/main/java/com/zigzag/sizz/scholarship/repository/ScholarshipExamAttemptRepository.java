package com.zigzag.sizz.scholarship.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.zigzag.sizz.scholarship.model.ScholarshipExamAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScholarshipExamAttemptRepository extends JpaRepository<ScholarshipExamAttempt, UUID> {
    List<ScholarshipExamAttempt> findAllByApplicationId(UUID applicationId);
    Optional<ScholarshipExamAttempt> findByApplicationIdAndFormVersionId(UUID applicationId, UUID formVersionId);
    List<ScholarshipExamAttempt> findAllByApplicationCallId(UUID callId);
}
