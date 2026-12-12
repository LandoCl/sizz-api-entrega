package com.zigzag.sizz.integration.k40;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import com.zigzag.sizz.scholarship.model.ScholarshipGrant;
import com.zigzag.sizz.scholarship.repository.ScholarshipGrantRepository;
import com.zigzag.sizz.scholarship.service.ScholarshipMonthlyHoursService;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class K40IntegrationService {
    private final UserRepository users;
    private final ScholarshipGrantRepository grants;
    private final GuideAttendanceRepository attendance;
    private final ScholarshipMonthlyHoursService monthlyHours;

    public K40IntegrationService(UserRepository users, ScholarshipGrantRepository grants,
                                 GuideAttendanceRepository attendance, ScholarshipMonthlyHoursService monthlyHours) {
        this.users = users; this.grants = grants; this.attendance = attendance; this.monthlyHours = monthlyHours;
    }

    @Transactional(readOnly = true)
    public List<K40Responses.PendingGuide> pendingGuides() {
        return users.findUsersPendingK40Enrollment().stream()
                .map(user -> new K40Responses.PendingGuide(user.getId(), user.getFirstName(), user.getLastName())).toList();
    }

    @Transactional(readOnly = true)
    public List<K40Responses.ActiveGuide> activeGuides(LocalDate date) {
        return grants.findAllByPeriod_StartDateLessThanEqualAndPeriod_EndDateGreaterThanEqual(date, date).stream()
                .filter(grant -> activeOn(grant, date))
                .map(ScholarshipGrant::getStudent).filter(user -> user.getK40UserId() != null)
                .map(user -> new K40Responses.ActiveGuide(user.getId(), user.getK40UserId())).distinct().toList();
    }

    @Transactional
    public K40Responses.Enrollment assignTerminalId(UUID studentId, String terminalUserId) {
        var user = users.findById(studentId).orElseThrow(() -> notFound("Guía no encontrado"));
        if (!grants.existsByStudentId(studentId)) throw badRequest("Solo se activa en la K40 a guías con una beca otorgada");
        var existing = users.findByK40UserId(terminalUserId);
        if (existing.isPresent() && !existing.get().getId().equals(studentId)) throw conflict("El ID ya está asignado a otro guía");
        try {
            user.assignK40UserId(terminalUserId);
            users.saveAndFlush(user);
        } catch (IllegalStateException exception) {
            throw conflict(exception.getMessage());
        } catch (DataIntegrityViolationException exception) {
            throw conflict("El ID ya está asignado a otro guía");
        }
        return new K40Responses.Enrollment(user.getId(), user.getK40UserId());
    }

    @Transactional
    public K40Responses.DailyAttendance recordDaily(K40Requests.DailyPunches request) {
        var user = users.findByK40UserId(request.terminalUserId()).orElseThrow(() -> notFound("Guía de la K40 no encontrado"));
        var matching = grants.findAllByStudent_Id(user.getId()).stream()
                .filter(grant -> activeOn(grant, request.date()))
                .findFirst().orElseThrow(() -> notFound("No hay una beca activa para el guía en esa fecha"));
        var grant = grants.findByIdForUpdate(matching.getId()).orElseThrow(() -> notFound("Beca otorgada no encontrada"));
        var marks = request.punches().stream().sorted().map(request.date()::atTime).toList();
        var record = attendance.findForUpdate(grant.getId(), request.date())
                .orElseGet(() -> new GuideAttendance(grant, request.date()));
        record.recordPunches(marks);
        var saved = attendance.save(record);
        recalculateMonth(grant, request.date());
        return response(saved, user.getK40UserId());
    }

    @Transactional(readOnly = true)
    public List<K40Responses.DailyAttendance> list(UUID grantId) {
        if (!grants.existsById(grantId)) throw notFound("Beca otorgada no encontrada");
        return attendance.findAllByGrantIdOrderByWorkDate(grantId).stream()
                .map(value -> response(value, value.getGrant().getStudent().getK40UserId())).toList();
    }

    @Transactional
    public K40Responses.DailyAttendance resolve(UUID attendanceId, LocalTime exitTime, String explanation, UUID adminId) {
        var grantId = attendance.findGrantIdById(attendanceId).orElseThrow(() -> notFound("Asistencia no encontrada"));
        var grant = grants.findByIdForUpdate(grantId).orElseThrow(() -> notFound("Beca otorgada no encontrada"));
        var record = attendance.findById(attendanceId).orElseThrow(() -> notFound("Asistencia no encontrada"));
        var admin = users.findById(adminId).orElseThrow(() -> notFound("Administrador no encontrado"));
        try {
            record.resolve(exitTime, explanation, admin);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw badRequest(exception.getMessage());
        }
        var saved = attendance.save(record);
        recalculateMonth(grant, record.getWorkDate());
        return response(saved, users.findById(grant.getStudentId()).map(User::getK40UserId).orElse(null));
    }

    private boolean activeOn(ScholarshipGrant grant, LocalDate date) {
        return !date.isBefore(grant.getPeriod().getStartDate()) && !date.isAfter(grant.getPeriod().getEndDate())
                && monthNumber(grant, date) <= grant.getDurationMonths();
    }

    private int monthNumber(ScholarshipGrant grant, LocalDate date) {
        return Math.toIntExact(ChronoUnit.MONTHS.between(grant.getPeriod().getStartDate().withDayOfMonth(1), date.withDayOfMonth(1)) + 1);
    }

    private void recalculateMonth(ScholarshipGrant grant, LocalDate date) {
        var periodStart = grant.getPeriod().getStartDate();
        var monthNumber = monthNumber(grant, date);
        if (monthNumber < 1 || monthNumber > grant.getDurationMonths()) throw badRequest("La fecha no pertenece a un mes de la beca");
        var from = periodStart.withDayOfMonth(1).plusMonths(monthNumber - 1L);
        if (from.isBefore(periodStart)) from = periodStart;
        var to = from.withDayOfMonth(1).plusMonths(1).minusDays(1);
        if (to.isAfter(grant.getPeriod().getEndDate())) to = grant.getPeriod().getEndDate();
        long minutes = attendance.findAllByGrantIdAndWorkDateBetween(grant.getId(), from, to).stream()
                .mapToLong(GuideAttendance::getWorkedMinutes).sum();
        var hours = BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        monthlyHours.recordClockHours(grant.getId(), monthNumber, hours);
    }

    private K40Responses.DailyAttendance response(GuideAttendance value, String terminalUserId) {
        var hours = BigDecimal.valueOf(value.getWorkedMinutes()).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        return new K40Responses.DailyAttendance(value.getId(), value.getGrant().getId(), terminalUserId,
                value.getWorkDate(), value.getPunchCount(), value.getFirstPunch(), value.getLastPunch(),
                value.getWorkedMinutes(), hours, value.getStatus().name(), value.getExplanation(),
                value.getResolvedById(), value.getResolvedAt());
    }

    private ResponseStatusException badRequest(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    private ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
}
