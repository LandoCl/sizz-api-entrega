package com.zigzag.sizz.scholarship.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import com.zigzag.sizz.scholarship.api.ScholarshipResponses;
import com.zigzag.sizz.scholarship.model.ScholarshipGrant;
import com.zigzag.sizz.scholarship.model.ScholarshipMonthlyHours;
import com.zigzag.sizz.scholarship.repository.ScholarshipGrantRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipMonthlyHoursRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ScholarshipMonthlyHoursService {
    private final ScholarshipGrantRepository grants;
    private final ScholarshipMonthlyHoursRepository months;

    public ScholarshipMonthlyHoursService(ScholarshipGrantRepository grants, ScholarshipMonthlyHoursRepository months) {
        this.grants = grants; this.months = months;
    }

    @Transactional(readOnly = true)
    public List<ScholarshipResponses.MonthlyHours> list(UUID grantId) {
        var grant = grant(grantId);
        return list(grant);
    }

    @Transactional(readOnly = true)
    public List<ScholarshipResponses.MonthlyHours> listForStudent(UUID grantId, UUID studentId) {
        var grant = grant(grantId);
        if (!grant.getStudentId().equals(studentId)) throw notFound("Beca otorgada no encontrada");
        return list(grant);
    }

    private List<ScholarshipResponses.MonthlyHours> list(ScholarshipGrant grant) {
        UUID grantId = grant.getId();
        var recorded = months.findAllByGrantIdOrderByMonthNumber(grantId).stream()
                .collect(java.util.stream.Collectors.toMap(ScholarshipMonthlyHours::getMonthNumber, value -> value));
        return java.util.stream.IntStream.rangeClosed(1, grant.getDurationMonths())
                .mapToObj(number -> result(grant, recorded.get(number) == null
                        ? new ScholarshipMonthlyHours(grant, number) : recorded.get(number))).toList();
    }

    @Transactional
    public ScholarshipResponses.MonthlyHours recordClockHours(UUID grantId, int monthNumber, BigDecimal hours) {
        var grant = lockGrant(grantId);
        validateMonth(grant, monthNumber);
        nonNegative(hours);
        var entry = entry(grant, monthNumber);
        var minimumToPreserveTransfers = entry.getCarriedOutHours().signum() == 0 ? BigDecimal.ZERO
                : grant.getMonthlyHoursSnapshot().add(entry.getCarriedOutHours());
        if (hours.add(entry.getExtraHours()).compareTo(minimumToPreserveTransfers) < 0) {
            throw badRequest("No se pueden reducir las horas por debajo del excedente que ya fue transferido");
        }
        entry.recordClockHours(hours);
        return result(grant, months.save(entry));
    }

    @Transactional
    public ScholarshipResponses.MonthlyHours addExtraHours(UUID grantId, int monthNumber, BigDecimal hours) {
        var grant = lockGrant(grantId);
        validateMonth(grant, monthNumber);
        positive(hours);
        var entry = entry(grant, monthNumber);
        entry.addExtraHours(hours);
        return result(grant, months.save(entry));
    }

    @Transactional
    public ScholarshipResponses.MonthlyHours transferExcess(UUID grantId, int monthNumber, BigDecimal hours) {
        var grant = lockGrant(grantId);
        validateMonth(grant, monthNumber);
        if (monthNumber == grant.getDurationMonths()) throw badRequest("El último mes de la beca no tiene un mes posterior al que transferir horas");
        positive(hours);
        var source = entry(grant, monthNumber);
        var available = source.getClockHours().add(source.getExtraHours())
                .subtract(grant.getMonthlyHoursSnapshot()).subtract(source.getCarriedOutHours()).max(BigDecimal.ZERO);
        if (hours.compareTo(available) > 0) throw badRequest("Solo se pueden transferir horas excedentes del límite mensual");
        var target = entry(grant, monthNumber + 1);
        source.addCarriedOutHours(hours);
        target.addCarriedInHours(hours);
        months.save(source);
        return result(grant, months.save(target));
    }

    private ScholarshipResponses.MonthlyHours result(ScholarshipGrant grant, ScholarshipMonthlyHours entry) {
        var credited = entry.getClockHours().add(entry.getExtraHours()).add(entry.getCarriedInHours());
        var estimate = MonthlyScholarshipCalculator.calculate(grant.getMonthlyHoursSnapshot(),
                grant.getMonthlyAmountSnapshot(), credited);
        var carryable = entry.getClockHours().add(entry.getExtraHours()).subtract(grant.getMonthlyHoursSnapshot())
                .subtract(entry.getCarriedOutHours()).max(BigDecimal.ZERO);
        return new ScholarshipResponses.MonthlyHours(grant.getId(), entry.getMonthNumber(), grant.getMonthlyHoursSnapshot(),
                estimate.minimumHours(), entry.getClockHours(), entry.getExtraHours(), entry.getCarriedInHours(), credited,
                grant.getMonthlyHoursSnapshot().subtract(credited).max(BigDecimal.ZERO), estimate.eligible(), estimate.payableHours(), estimate.estimatedAmount(), estimate.excessHours(),
                carryable, entry.getCarriedOutHours());
    }

    private ScholarshipMonthlyHours entry(ScholarshipGrant grant, int monthNumber) {
        return months.findForUpdate(grant.getId(), monthNumber).orElseGet(() -> new ScholarshipMonthlyHours(grant, monthNumber));
    }
    private ScholarshipGrant grant(UUID id) { return grants.findById(id).orElseThrow(() -> notFound("Beca otorgada no encontrada")); }
    private ScholarshipGrant lockGrant(UUID id) { return grants.findByIdForUpdate(id).orElseThrow(() -> notFound("Beca otorgada no encontrada")); }
    private void validateMonth(ScholarshipGrant grant, int month) {
        if (month < 1 || month > grant.getDurationMonths()) throw badRequest("El mes debe estar dentro de la duración de la beca");
    }
    private void nonNegative(BigDecimal hours) { if (hours == null || hours.signum() < 0) throw badRequest("Las horas no pueden ser negativas"); }
    private void positive(BigDecimal hours) { if (hours == null || hours.signum() <= 0) throw badRequest("Las horas deben ser mayores que cero"); }
    private ResponseStatusException badRequest(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
}
