package com.zigzag.sizz.scholarship.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.zigzag.sizz.scholarship.api.EvaluationResponses;
import com.zigzag.sizz.scholarship.model.ApplicationStatus;
import com.zigzag.sizz.scholarship.model.FormPurpose;
import com.zigzag.sizz.scholarship.repository.ScholarshipApplicationRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipCallFormRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipCallRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipExamAttemptRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipGrantRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipTrainingAttendanceRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipTrainingSessionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ScholarshipMeritService {
    private static final BigDecimal EXAM_WEIGHT = new BigDecimal("0.70");
    private static final BigDecimal ATTENDANCE_WEIGHT = new BigDecimal("0.30");
    private final ScholarshipCallRepository calls;
    private final ScholarshipApplicationRepository applications;
    private final ScholarshipCallFormRepository assignments;
    private final ScholarshipExamAttemptRepository attempts;
    private final ScholarshipTrainingSessionRepository sessions;
    private final ScholarshipTrainingAttendanceRepository attendance;
    private final ScholarshipGrantRepository grants;

    public ScholarshipMeritService(ScholarshipCallRepository calls, ScholarshipApplicationRepository applications,
            ScholarshipCallFormRepository assignments, ScholarshipExamAttemptRepository attempts,
            ScholarshipTrainingSessionRepository sessions, ScholarshipTrainingAttendanceRepository attendance,
            ScholarshipGrantRepository grants) {
        this.calls = calls; this.applications = applications; this.assignments = assignments; this.attempts = attempts;
        this.sessions = sessions; this.attendance = attendance; this.grants = grants;
    }

    @Transactional(readOnly = true)
    public EvaluationResponses.MeritList list(UUID callId) {
        var call = calls.findById(callId).orElseThrow(() -> notFound("Convocatoria no encontrada"));
        var examForms = assignments.findAllByCallIdAndApplicationTypeIsNull(callId).stream()
                .filter(form -> form.getFormVersion().getForm().getPurpose() == FormPurpose.EXAM)
                .map(form -> form.getFormVersion().getId()).toList();

        var trainingSessions = sessions.findAllByCallIdOrderByName(callId);
        if (examForms.isEmpty() || trainingSessions.isEmpty() || trainingSessions.stream()
                .map(session -> session.getWeight()).reduce(BigDecimal.ZERO, BigDecimal::add).compareTo(BigDecimal.valueOf(100)) != 0) {
            return new EvaluationResponses.MeritList(callId, BigDecimal.valueOf(70), BigDecimal.valueOf(30), List.of());
        }
        var present = attendance.findAllBySessionCallId(callId).stream()
                .map(item -> new Presence(item.getStudent().getId(), item.getSession().getId())).collect(Collectors.toSet());
        var attemptsByApplication = attempts.findAllByApplicationCallId(callId).stream()
                .collect(Collectors.groupingBy(item -> item.getApplication().getId()));

        var ranked = applications.findAllByCallIdOrderByCreatedAtAsc(callId).stream()
                .filter(application -> application.getStatus() == ApplicationStatus.VALIDATED)
                .filter(application -> !grants.existsByStudentIdAndPeriodId(application.getStudent().getId(), call.getPeriod().getId()))
                .map(application -> {
                    var completed = attemptsByApplication.getOrDefault(application.getId(), List.of()).stream()
                            .filter(attempt -> examForms.contains(attempt.getFormVersion().getId())).toList();
                    if (completed.size() != examForms.size()) return null;
                    BigDecimal examPercent = completed.stream().map(item -> item.getScorePercent())
                            .reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(examForms.size()), 2, RoundingMode.HALF_UP);
                    BigDecimal attendancePercent = trainingSessions.stream().filter(session -> present.contains(new Presence(application.getStudent().getId(), session.getId())))
                            .map(session -> session.getWeight()).reduce(BigDecimal.ZERO, BigDecimal::add);
                    BigDecimal finalPercent = examPercent.multiply(EXAM_WEIGHT).add(attendancePercent.multiply(ATTENDANCE_WEIGHT))
                            .setScale(2, RoundingMode.HALF_UP);
                    return new Scored(application, examPercent, attendancePercent, finalPercent);
                }).filter(java.util.Objects::nonNull)
                .sorted(Comparator.comparing(Scored::total).reversed().thenComparing(Scored::exam, Comparator.reverseOrder())
                        .thenComparing(scored -> scored.application().getSubmittedAt(), Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(scored -> scored.application().getStudent().getId()))
                .toList();
        var results = java.util.stream.IntStream.range(0, ranked.size()).mapToObj(index -> {
            var scored = ranked.get(index);
            var student = scored.application().getStudent();
            return new EvaluationResponses.Merit(index + 1, scored.application().getId(), student.getId(),
                    student.getFirstName(), student.getLastName(), scored.exam(), scored.attendance(), scored.total());
        }).toList();
        return new EvaluationResponses.MeritList(callId, BigDecimal.valueOf(70), BigDecimal.valueOf(30), results);
    }

    @Transactional(readOnly = true)
    public boolean isRankedApplicant(UUID callId, UUID studentId) {
        return list(callId).applicants().stream().anyMatch(item -> item.studentId().equals(studentId));
    }

    private record Presence(UUID studentId, UUID sessionId) {}
    private record Scored(com.zigzag.sizz.scholarship.model.ScholarshipApplication application,
                          BigDecimal exam, BigDecimal attendance, BigDecimal total) {}
    private ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
}
