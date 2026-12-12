package com.zigzag.sizz.scholarship.repository;

import java.util.List;
import java.util.UUID;
import java.util.Optional;

import com.zigzag.sizz.scholarship.model.ScholarshipTrainingSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ScholarshipTrainingSessionRepository extends JpaRepository<ScholarshipTrainingSession, UUID> {
    @Query("select s.call.id from ScholarshipTrainingSession s where s.id = ?1")
    Optional<UUID> findCallIdById(UUID sessionId);

    List<ScholarshipTrainingSession> findAllByCallIdOrderByName(UUID callId);
}
