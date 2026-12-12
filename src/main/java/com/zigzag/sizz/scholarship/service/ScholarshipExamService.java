package com.zigzag.sizz.scholarship.service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.zigzag.sizz.scholarship.api.EvaluationRequests;
import com.zigzag.sizz.scholarship.api.EvaluationResponses;
import com.zigzag.sizz.scholarship.model.ApplicationStatus;
import com.zigzag.sizz.scholarship.model.FormFieldType;
import com.zigzag.sizz.scholarship.model.FormPurpose;
import com.zigzag.sizz.scholarship.model.ScholarshipExamAnswer;
import com.zigzag.sizz.scholarship.model.ScholarshipExamAttempt;
import com.zigzag.sizz.scholarship.repository.ScholarshipApplicationRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipCallFormRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipExamAnswerRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipExamAttemptRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
public class ScholarshipExamService {
    private final ScholarshipApplicationRepository applications;
    private final ScholarshipCallFormRepository assignments;
    private final ScholarshipExamAttemptRepository attempts;
    private final ScholarshipExamAnswerRepository answers;
    private final ScholarshipApplicationService applicationService;
    private final ObjectMapper json;

    public ScholarshipExamService(ScholarshipApplicationRepository applications, ScholarshipCallFormRepository assignments,
            ScholarshipExamAttemptRepository attempts, ScholarshipExamAnswerRepository answers,
            ScholarshipApplicationService applicationService, ObjectMapper json) {
        this.applications = applications; this.assignments = assignments; this.attempts = attempts;
        this.answers = answers; this.applicationService = applicationService; this.json = json;
    }

    @Transactional(readOnly = true)
    public List<EvaluationResponses.Exam> available(UUID applicationId, UUID studentId) {
        var application = owned(applicationId, studentId);
        if (application.getStatus() != ApplicationStatus.VALIDATED) throw badRequest("Solo las solicitudes con documentos validados pueden presentar evaluaciones");
        return assignments.findAllByCallIdAndApplicationTypeIsNull(application.getCall().getId()).stream()
                .filter(assignment -> assignment.getFormVersion().getForm().getPurpose() == FormPurpose.EXAM)
                .map(assignment -> EvaluationResponses.Exam.from(assignment.getFormVersion(),
                        attempts.findByApplicationIdAndFormVersionId(applicationId, assignment.getFormVersion().getId()).orElse(null)))
                .toList();
    }

    @Transactional
    public EvaluationResponses.Exam submit(UUID applicationId, UUID formVersionId, EvaluationRequests.Exam request, UUID studentId) {
        var application = owned(applicationId, studentId);
        if (application.getStatus() != ApplicationStatus.VALIDATED) throw badRequest("Solo las solicitudes con documentos validados pueden presentar evaluaciones");
        var assignment = assignments.findAllByCallIdAndApplicationTypeIsNull(application.getCall().getId()).stream()
                .filter(value -> value.getFormVersion().getId().equals(formVersionId)
                        && value.getFormVersion().getForm().getPurpose() == FormPurpose.EXAM).findFirst()
                .orElseThrow(() -> notFound("Evaluación no asignada a esta convocatoria"));
        var version = assignment.getFormVersion();
        if (attempts.findByApplicationIdAndFormVersionId(applicationId, formVersionId).isPresent()) throw conflict("Esta evaluación ya fue contestada");
        var fields = version.getFields();
        Map<String, com.zigzag.sizz.scholarship.model.ScholarshipFormField> byKey = new HashMap<>();
        fields.forEach(field -> byKey.put(field.getKey(), field));
        request.answers().forEach((key, value) -> {
            var field = byKey.get(key);
            if (field == null) throw badRequest("La respuesta contiene una pregunta que no pertenece al examen");
            applicationService.validateAnswer(field, value);
        });
        for (var field : fields) if (field.isRequired() && (!request.answers().containsKey(field.getKey())
                || request.answers().get(field.getKey()) == null
                || request.answers().get(field.getKey()) instanceof String value && value.isBlank())) {
            throw badRequest("Contesta la pregunta obligatoria: " + field.getLabel());
        }
        if (fields.stream().anyMatch(field -> field.getCorrectAnswerJson() == null || field.getScoreWeight() == null)) {
            throw badRequest("El examen no tiene configurada una clave de respuestas válida");
        }
        BigDecimal totalWeight = fields.stream().map(com.zigzag.sizz.scholarship.model.ScholarshipFormField::getScoreWeight)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalWeight.signum() <= 0) throw badRequest("El examen no tiene ponderaciones válidas");
        BigDecimal earned = BigDecimal.ZERO;
        for (var field : fields) if (request.answers().containsKey(field.getKey()) && correct(field, request.answers().get(field.getKey()))) {
            earned = earned.add(field.getScoreWeight());
        }
        BigDecimal score = ExamScoring.percentage(earned, totalWeight);
        var attempt = new ScholarshipExamAttempt(application, version, score);
        try { attempts.saveAndFlush(attempt); }
        catch (DataIntegrityViolationException exception) { throw conflict("Esta evaluación ya fue contestada"); }
        request.answers().forEach((key, value) -> answers.save(new ScholarshipExamAnswer(attempt, key, writeJson(value))));
        return EvaluationResponses.Exam.from(version, attempt);
    }

    private boolean correct(com.zigzag.sizz.scholarship.model.ScholarshipFormField field, Object answer) {
        Object expected;
        try { expected = json.readValue(field.getCorrectAnswerJson(), Object.class); }
        catch (Exception exception) { throw new IllegalStateException("Stored exam key is not valid JSON", exception); }
        return ExamScoring.matches(field.getType(), answer, expected);
    }
    private String writeJson(Object value) {
        try { return json.writeValueAsString(value); } catch (Exception exception) { throw badRequest("Una respuesta no tiene formato válido"); }
    }
    private com.zigzag.sizz.scholarship.model.ScholarshipApplication owned(UUID id, UUID studentId) {
        return applications.findByIdAndStudentId(id, studentId).orElseThrow(() -> notFound("Solicitud no encontrada"));
    }
    private ResponseStatusException badRequest(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    private ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
}
