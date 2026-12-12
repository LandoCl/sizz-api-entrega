package com.zigzag.sizz.scholarship.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.scholarship.api.EvaluationResponses;
import com.zigzag.sizz.scholarship.api.TrainingRequests;
import com.zigzag.sizz.scholarship.model.CallStatus;
import com.zigzag.sizz.scholarship.model.ScholarshipTrainingAttendance;
import com.zigzag.sizz.scholarship.model.ScholarshipTrainingSession;
import com.zigzag.sizz.scholarship.repository.ScholarshipCallRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipGrantRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipTrainingAttendanceRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipTrainingSessionRepository;
import com.zigzag.sizz.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ScholarshipTrainingService {
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100.000");
    private final ScholarshipCallRepository calls;
    private final ScholarshipTrainingSessionRepository sessions;
    private final ScholarshipTrainingAttendanceRepository attendance;
    private final ScholarshipGrantRepository grants;
    private final UserRepository users;

    public ScholarshipTrainingService(ScholarshipCallRepository calls, ScholarshipTrainingSessionRepository sessions,
            ScholarshipTrainingAttendanceRepository attendance, ScholarshipGrantRepository grants, UserRepository users) {
        this.calls = calls; this.sessions = sessions; this.attendance = attendance; this.grants = grants; this.users = users;
    }

    @Transactional(readOnly = true)
    public List<EvaluationResponses.TrainingSession> list(UUID callId) {
        if (!calls.existsById(callId)) throw notFound("Convocatoria no encontrada");
        return sessions.findAllByCallIdOrderByName(callId).stream().map(session ->
                EvaluationResponses.TrainingSession.from(session, attendance.findAllBySessionId(session.getId()).size())).toList();
    }

    @Transactional
    public EvaluationResponses.TrainingSession create(UUID callId, TrainingRequests.Session request) {
        var call = calls.findByIdForUpdate(callId).orElseThrow(() -> notFound("Convocatoria no encontrada"));
        validateConfigurationEditable(callId);
        validateTotal(sessions.findAllByCallIdOrderByName(callId), null, request.weight());
        var saved = sessions.save(new ScholarshipTrainingSession(call, request.name(), request.weight()));
        return EvaluationResponses.TrainingSession.from(saved, 0);
    }

    @Transactional
    public EvaluationResponses.TrainingSession update(UUID sessionId, TrainingRequests.Session request) {
        var session = lockedSession(sessionId);
        validateConfigurationEditable(session.getCall().getId());
        validateTotal(sessions.findAllByCallIdOrderByName(session.getCall().getId()), sessionId, request.weight());
        session.update(request.name(), request.weight());
        return EvaluationResponses.TrainingSession.from(session, attendance.findAllBySessionId(sessionId).size());
    }

    @Transactional(readOnly = true)
    public List<EvaluationResponses.Attendance> attendance(UUID sessionId) {
        if (!sessions.existsById(sessionId)) throw notFound("Sesión no encontrada");
        return attendance.findAllBySessionId(sessionId).stream().map(EvaluationResponses.Attendance::from)
                .sorted(java.util.Comparator.comparing(EvaluationResponses.Attendance::lastName)
                        .thenComparing(EvaluationResponses.Attendance::firstName)).toList();
    }

    @Transactional
    public EvaluationResponses.Attendance present(UUID sessionId, UUID studentId, UUID adminId) {
        var session = lockedSession(sessionId);
        if (session.getCall().getStatus() == CallStatus.DRAFT || grants.existsByCallId(session.getCall().getId())) {
            throw badRequest("El pase de lista requiere una convocatoria abierta y se bloquea después de otorgar becas");
        }
        if (!configuredForCall(session.getCall().getId())) throw badRequest("Configura capacitaciones con ponderaciones que sumen 100% antes del pase de lista");
        var student = users.findById(studentId).orElseThrow(() -> notFound("Alumno no encontrado"));
        var admin = users.findById(adminId).orElseThrow(() -> notFound("Administrador no encontrado"));
        var existing = attendance.findBySessionIdAndStudentId(sessionId, studentId);
        return EvaluationResponses.Attendance.from(existing.orElseGet(() -> attendance.save(new ScholarshipTrainingAttendance(session, student, admin))));
    }

    @Transactional
    public void absent(UUID sessionId, UUID studentId) {
        var session = lockedSession(sessionId);
        if (session.getCall().getStatus() == CallStatus.DRAFT) throw badRequest("No se puede pasar lista en una convocatoria en borrador");
        if (grants.existsByCallId(session.getCall().getId())) throw badRequest("El pase de lista se bloquea después de otorgar becas");
        attendance.deleteBySessionIdAndStudentId(sessionId, studentId);
    }

    public boolean configuredForCall(UUID callId) {
        var all = sessions.findAllByCallIdOrderByName(callId);
        return !all.isEmpty() && all.stream().map(ScholarshipTrainingSession::getWeight)
                .reduce(BigDecimal.ZERO, BigDecimal::add).compareTo(ONE_HUNDRED) == 0;
    }

    private ScholarshipTrainingSession lockedSession(UUID sessionId) {
        var callId = sessions.findCallIdById(sessionId).orElseThrow(() -> notFound("Sesión no encontrada"));
        calls.findByIdForUpdate(callId).orElseThrow(() -> notFound("Convocatoria no encontrada"));
        // Load session state only after concurrent configuration changes have committed.
        return sessions.findById(sessionId).orElseThrow(() -> notFound("Sesión no encontrada"));
    }

    private void validateConfigurationEditable(UUID callId) {
        if (grants.existsByCallId(callId) || !attendance.findAllBySessionCallId(callId).isEmpty()) {
            throw badRequest("Las sesiones y ponderaciones se bloquean al iniciar el pase de lista o al otorgar becas");
        }
    }

    private void validateTotal(List<ScholarshipTrainingSession> current, UUID updatingId, BigDecimal nextWeight) {
        BigDecimal total = current.stream().filter(session -> !session.getId().equals(updatingId))
                .map(ScholarshipTrainingSession::getWeight).reduce(BigDecimal.ZERO, BigDecimal::add).add(nextWeight);
        if (total.compareTo(ONE_HUNDRED) > 0) throw badRequest("La suma de ponderaciones de las sesiones no puede superar 100%");
    }
    private ResponseStatusException badRequest(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
}
