package com.zigzag.sizz.scholarship.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.zigzag.sizz.scholarship.model.ScholarshipTrainingAttendance;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScholarshipTrainingAttendanceRepository extends JpaRepository<ScholarshipTrainingAttendance, UUID> {
    List<ScholarshipTrainingAttendance> findAllBySessionId(UUID sessionId);
    List<ScholarshipTrainingAttendance> findAllBySessionCallId(UUID callId);
    Optional<ScholarshipTrainingAttendance> findBySessionIdAndStudentId(UUID sessionId, UUID studentId);
    boolean existsBySessionIdAndStudentId(UUID sessionId, UUID studentId);
    void deleteBySessionIdAndStudentId(UUID sessionId, UUID studentId);
}
