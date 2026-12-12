package com.zigzag.sizz.scholarship.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.scholarship.model.ScholarshipExamAttempt;
import com.zigzag.sizz.scholarship.model.ScholarshipFormVersion;
import com.zigzag.sizz.scholarship.model.ScholarshipTrainingAttendance;
import com.zigzag.sizz.scholarship.model.ScholarshipTrainingSession;

public final class EvaluationResponses {
    private EvaluationResponses() {}
    public record Exam(UUID formVersionId, String name, DynamicFormResponses.Version form,
                       BigDecimal scorePercent, Instant submittedAt) {
        public static Exam from(ScholarshipFormVersion version, ScholarshipExamAttempt attempt) {
            return new Exam(version.getId(), version.getForm().getName(), DynamicFormResponses.Version.from(version),
                    attempt == null ? null : attempt.getScorePercent(), attempt == null ? null : attempt.getSubmittedAt());
        }
    }
    public record TrainingSession(UUID id, UUID callId, String name, BigDecimal weight, long presentCount) {
        public static TrainingSession from(ScholarshipTrainingSession session, long presentCount) {
            return new TrainingSession(session.getId(), session.getCall().getId(), session.getName(), session.getWeight(), presentCount);
        }
    }
    public record Attendance(UUID studentId, String email, String firstName, String lastName, Instant markedAt) {
        public static Attendance from(ScholarshipTrainingAttendance attendance) {
            var student = attendance.getStudent();
            return new Attendance(student.getId(), student.getEmail(), student.getFirstName(), student.getLastName(), attendance.getMarkedAt());
        }
    }
    public record Merit(int rank, UUID applicationId, UUID studentId, String firstName, String lastName,
                        BigDecimal examPercent, BigDecimal attendancePercent, BigDecimal finalPercent) {}
    public record MeritList(UUID callId, BigDecimal examWeight, BigDecimal attendanceWeight, List<Merit> applicants) {}
}
