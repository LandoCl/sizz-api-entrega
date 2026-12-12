package com.zigzag.sizz.scholarship.service;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.zigzag.sizz.scholarship.api.ScholarshipRequests;
import com.zigzag.sizz.scholarship.api.ScholarshipResponses;
import com.zigzag.sizz.scholarship.model.ScholarshipCall;
import com.zigzag.sizz.scholarship.model.ScholarshipCategory;
import com.zigzag.sizz.scholarship.model.ScholarshipGrant;
import com.zigzag.sizz.scholarship.model.ScholarshipPeriod;
import com.zigzag.sizz.scholarship.model.FormPurpose;
import com.zigzag.sizz.scholarship.repository.ScholarshipCallRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipCallFormRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipApplicationRepository;
import com.zigzag.sizz.scholarship.model.ApplicationStatus;
import com.zigzag.sizz.scholarship.repository.ScholarshipCategoryRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipGrantRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipPeriodRepository;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ScholarshipService {

    private final ScholarshipPeriodRepository periods;
    private final ScholarshipCategoryRepository categories;
    private final ScholarshipCallRepository calls;
    private final ScholarshipGrantRepository grants;
    private final UserRepository users;
    private final ScholarshipCallFormRepository callForms;
    private final ScholarshipApplicationRepository applications;
    private final ScholarshipTrainingService training;
    private final ScholarshipMeritService merit;

    public ScholarshipService(ScholarshipPeriodRepository periods, ScholarshipCategoryRepository categories,
                              ScholarshipCallRepository calls, ScholarshipGrantRepository grants, UserRepository users,
                              ScholarshipCallFormRepository callForms, ScholarshipApplicationRepository applications,
                              ScholarshipTrainingService training, ScholarshipMeritService merit) {
        this.periods = periods;
        this.categories = categories;
        this.calls = calls;
        this.grants = grants;
        this.users = users;
        this.callForms = callForms;
        this.applications = applications;
        this.training = training;
        this.merit = merit;
    }

    @Transactional(readOnly = true)
    public List<ScholarshipResponses.Period> listPeriods() {
        return periods.findAll().stream().map(ScholarshipResponses.Period::from).toList();
    }

    @Transactional
    public ScholarshipResponses.Period setPeriodActive(UUID id, boolean active) {
        var period = periods.findById(id).orElseThrow(() -> notFound("Periodo no encontrado"));
        period.setActive(active);
        return ScholarshipResponses.Period.from(periods.save(period));
    }

    @Transactional
    public ScholarshipResponses.Period createPeriod(ScholarshipRequests.Period request) {
        if (request.startDate().isAfter(request.endDate()) || periods.existsByNameIgnoreCase(request.name().trim())) {
            throw badRequest("El periodo requiere fechas válidas y un nombre único");
        }
        return ScholarshipResponses.Period.from(periods.save(new ScholarshipPeriod(request.name(), request.startDate(), request.endDate())));
    }

    @Transactional(readOnly = true)
    public List<ScholarshipResponses.Category> listCategories() {
        return categories.findAll().stream().map(ScholarshipResponses.Category::from).toList();
    }

    @Transactional
    public ScholarshipResponses.Category createCategory(ScholarshipRequests.Category request) {
        if (categories.existsByCodeIgnoreCase(request.code().trim())) {
            throw conflict("Ya existe una categoría con ese código");
        }
        var category = new ScholarshipCategory(request.code(), request.name(), request.monthlyAmount(), request.monthlyHours());
        if (request.active() != null) category.setActive(request.active());
        return ScholarshipResponses.Category.from(categories.save(category));
    }

    @Transactional
    public ScholarshipResponses.Category updateCategory(UUID id, ScholarshipRequests.Category request) {
        var category = categories.findById(id).orElseThrow(() -> notFound("Categoría no encontrada"));
        if (!category.getCode().equalsIgnoreCase(request.code().trim()) && categories.existsByCodeIgnoreCase(request.code().trim())) {
            throw conflict("Ya existe una categoría con ese código");
        }
        category.update(request.code(), request.name(), request.monthlyAmount(), request.monthlyHours());
        if (request.active() != null) category.setActive(request.active());
        return ScholarshipResponses.Category.from(category);
    }

    @Transactional(readOnly = true)
    public List<ScholarshipResponses.Call> listCalls() {
        return calls.findAll().stream().map(ScholarshipResponses.Call::from).toList();
    }

    @Transactional
    public ScholarshipResponses.Call createCall(ScholarshipRequests.Call request) {
        var period = periods.findById(request.periodId()).orElseThrow(() -> notFound("Periodo no encontrado"));
        if (!period.isActive()) throw badRequest("El periodo está deshabilitado");
        if (request.opensOn().isAfter(request.closesOn())) {
            throw badRequest("La apertura de la convocatoria no puede ser posterior al cierre");
        }
        var selectedCategories = categories.findAllById(request.categoryIds());
        if (selectedCategories.size() != request.categoryIds().size() || selectedCategories.stream().anyMatch(c -> !c.isActive())) {
            throw badRequest("Todas las categorías deben existir y estar activas");
        }
        var call = new ScholarshipCall(period, request.name(), request.opensOn(), request.closesOn(),
                request.durationMonths(), request.totalBudget(), request.applicationTypes(), Set.copyOf(selectedCategories));
        return ScholarshipResponses.Call.from(calls.save(call));
    }

    @Transactional
    public ScholarshipResponses.Call updateCall(UUID id, ScholarshipRequests.UpdateCall request) {
        var call = calls.findByIdForUpdate(id).orElseThrow(() -> notFound("Convocatoria no encontrada"));
        var types = request.applicationTypes() == null ? call.getApplicationTypes() : request.applicationTypes();
        var selectedCategories = request.categoryIds() == null ? call.getCategories() : Set.copyOf(categories.findAllById(request.categoryIds()));
        if (types.isEmpty() || selectedCategories.isEmpty()) throw badRequest("Selecciona al menos una modalidad y categoría");
        if (request.categoryIds() != null && selectedCategories.size() != request.categoryIds().size()) throw badRequest("Todas las categorías deben existir");
        var currentCategoryIds = call.getCategories().stream().map(c -> c.getId()).collect(java.util.stream.Collectors.toSet());
        if (selectedCategories.stream().anyMatch(c -> !c.isActive() && !currentCategoryIds.contains(c.getId()))) {
            throw badRequest("Las categorías nuevas deben estar activas");
        }
        try {
            call.updateGeneral(request.name(), request.opensOn(), request.closesOn(), request.durationMonths(), request.totalBudget());
            call.updateConfiguration(types, selectedCategories);
        } catch (IllegalArgumentException exception) {
            throw badRequest(exception.getMessage());
        }
        return ScholarshipResponses.Call.from(call);
    }

    @Transactional
    public ScholarshipResponses.Call changeCallStatus(UUID id, ScholarshipRequests.Status request) {
        var call = calls.findByIdForUpdate(id).orElseThrow(() -> notFound("Convocatoria no encontrada"));
        if (request.status() == com.zigzag.sizz.scholarship.model.CallStatus.OPEN) {
            var assigned = callForms.findAllByCallId(id);
            boolean missingApplication = call.getApplicationTypes().stream().anyMatch(type -> assigned.stream()
                    .noneMatch(form -> form.getFormVersion().getForm().getPurpose() == FormPurpose.APPLICATION
                            && type == form.getApplicationType()));
            if (missingApplication) {
                throw badRequest("Asigna un formulario de solicitud a cada modalidad antes de abrir la convocatoria");
            }
        }
        try {
            call.changeStatus(request.status());
        } catch (IllegalArgumentException exception) {
            throw badRequest(exception.getMessage());
        }
        return ScholarshipResponses.Call.from(call);
    }

    @Transactional
    public ScholarshipResponses.Grant award(UUID callId, ScholarshipRequests.Grant request, UUID adminId) {
        var call = calls.findByIdForUpdate(callId).orElseThrow(() -> notFound("Convocatoria no encontrada"));
        if (call.getStatus() != com.zigzag.sizz.scholarship.model.CallStatus.CLOSED) {
            throw badRequest("Solo se pueden otorgar becas después de cerrar la convocatoria");
        }
        var student = users.findById(request.studentId()).orElseThrow(() -> notFound("Alumno no encontrado"));
        User grantedBy = users.findById(adminId).orElseThrow(() -> notFound("Administrador no encontrado"));
        if (!applications.existsByStudentIdAndCallIdAndStatus(student.getId(), callId, ApplicationStatus.VALIDATED)) {
            throw badRequest("Solo se puede otorgar una beca a una solicitud con documentos validados");
        }
        if (!merit.isRankedApplicant(callId, student.getId())) {
            throw badRequest("El alumno debe completar todas las evaluaciones para aparecer en el orden de mérito");
        }
        if (grants.existsByStudentIdAndPeriodId(student.getId(), call.getPeriod().getId())) {
            throw conflict("El alumno ya tiene una beca otorgada para este periodo");
        }
        var category = call.getCategories().stream().filter(value -> value.getId().equals(request.categoryId()))
                .findFirst().orElseThrow(() -> badRequest("La categoría no está habilitada en esta convocatoria"));
        var grant = new ScholarshipGrant(call, student, category, grantedBy);
        if (grant.getCommittedAmount().compareTo(call.availableBudget()) > 0) {
            throw conflict("El otorgamiento excede el presupuesto disponible");
        }
        call.reserve(grant.getCommittedAmount());
        try {
            grants.saveAndFlush(grant);
        } catch (DataIntegrityViolationException exception) {
            throw conflict("El alumno ya recibió una beca para este periodo o el otorgamiento viola una regla de integridad");
        }
        return ScholarshipResponses.Grant.from(grant);
    }

    @Transactional(readOnly = true)
    public List<ScholarshipResponses.Grant> listGrants(UUID callId) {
        if (!calls.existsById(callId)) throw notFound("Convocatoria no encontrada");
        return grants.findAllByCallId(callId).stream().map(ScholarshipResponses.Grant::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ScholarshipResponses.Grant> listMyGrants(UUID studentId) {
        return grants.findAllByStudent_IdOrderByAwardedAtDesc(studentId).stream()
                .map(ScholarshipResponses.Grant::from).toList();
    }

    @Transactional(readOnly = true)
    public ScholarshipResponses.MonthlyEstimate estimateMonth(UUID grantId, ScholarshipRequests.MonthlyEstimate request) {
        var grant = grants.findById(grantId).orElseThrow(() -> notFound("Beca otorgada no encontrada"));
        if (request.monthNumber() > grant.getDurationMonths()) {
            throw badRequest("El mes debe estar dentro de la duración de la beca");
        }
        var estimate = MonthlyScholarshipCalculator.calculate(grant.getMonthlyHoursSnapshot(),
                grant.getMonthlyAmountSnapshot(), request.workedHours());
        return new ScholarshipResponses.MonthlyEstimate(grantId, request.monthNumber(), request.workedHours(),
                estimate.minimumHours(), estimate.eligible(), estimate.payableHours(), estimate.estimatedAmount(),
                estimate.excessHours());
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
