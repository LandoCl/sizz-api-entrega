package com.zigzag.sizz.scholarship.service;

import java.io.IOException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.zigzag.sizz.common.service.StorageKeyGenerator;
import com.zigzag.sizz.common.service.StorageService;
import org.springframework.beans.factory.annotation.Qualifier;
import com.zigzag.sizz.scholarship.api.ApplicationRequests;
import com.zigzag.sizz.scholarship.api.ApplicationResponses;
import com.zigzag.sizz.scholarship.api.ApplicationReviewRequest;
import com.zigzag.sizz.scholarship.api.DynamicFormResponses;
import com.zigzag.sizz.scholarship.model.ApplicationStatus;
import com.zigzag.sizz.scholarship.model.ApplicationFileStatus;
import com.zigzag.sizz.scholarship.model.AllowedFileType;
import com.zigzag.sizz.scholarship.model.ApplicationType;
import com.zigzag.sizz.scholarship.model.CallStatus;
import com.zigzag.sizz.scholarship.model.FormFieldType;
import com.zigzag.sizz.scholarship.model.FormPurpose;
import com.zigzag.sizz.scholarship.model.ScholarshipApplication;
import com.zigzag.sizz.scholarship.model.ScholarshipApplicationAnswer;
import com.zigzag.sizz.scholarship.model.ScholarshipApplicationFile;
import com.zigzag.sizz.scholarship.repository.ScholarshipApplicationAnswerRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipApplicationFileRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipApplicationRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipCallFormRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipCallRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipGrantRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipPeriodRepository;
import com.zigzag.sizz.user.repository.UserRepository;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
public class ScholarshipApplicationService {
    private final ScholarshipCallRepository calls;
    private final ScholarshipCallFormRepository callForms;
    private final ScholarshipPeriodRepository periods;
    private final ScholarshipGrantRepository grants;
    private final ScholarshipApplicationRepository applications;
    private final ScholarshipApplicationAnswerRepository answers;
    private final ScholarshipApplicationFileRepository files;
    private final UserRepository users;
    private final ObjectMapper json;
    private final StorageService storage;

    public ScholarshipApplicationService(ScholarshipCallRepository calls, ScholarshipCallFormRepository callForms,
            ScholarshipPeriodRepository periods, ScholarshipGrantRepository grants,
            ScholarshipApplicationRepository applications, ScholarshipApplicationAnswerRepository answers,
            ScholarshipApplicationFileRepository files, UserRepository users, ObjectMapper json,
            @Qualifier("scholarshipStorageService") StorageService storage) {
        this.calls = calls; this.callForms = callForms; this.periods = periods; this.grants = grants;
        this.applications = applications; this.answers = answers; this.files = files; this.users = users; this.json = json;
        this.storage = storage;
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponses.PublicCall> publicCalls() {
        LocalDate today = LocalDate.now();
        return calls.findAllByStatusAndOpensOnLessThanEqualAndClosesOnGreaterThanEqual(CallStatus.OPEN, today, today).stream()
                .map(call -> new ApplicationResponses.PublicCall(call.getId(), call.getName(), call.getPeriod().getId(),
                        call.getPeriod().getName(), call.getOpensOn(), call.getClosesOn(), call.getDurationMonths(), call.getApplicationTypes()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponses.OpenCall> openCalls(UUID studentId) {
        LocalDate today = LocalDate.now();
        return calls.findAllByStatusAndOpensOnLessThanEqualAndClosesOnGreaterThanEqual(CallStatus.OPEN, today, today).stream()
                .filter(call -> !applications.existsByStudentIdAndPeriodId(studentId, call.getPeriod().getId())
                        && !grants.existsByStudentIdAndPeriodId(studentId, call.getPeriod().getId()))
                .filter(call -> {
                    var type = applicationTypeFor(call.getPeriod().getStartDate(), studentId);
                    return call.getApplicationTypes().contains(type) && callForms.findFirstByCallIdAndApplicationType(call.getId(), type)
                            .map(assignment -> assignment.getFormVersion().getForm().getPurpose() == FormPurpose.APPLICATION).orElse(false);
                })
                .map(call -> {
                    ApplicationType type = applicationTypeFor(call.getPeriod().getStartDate(), studentId);
                    var assigned = callForms.findFirstByCallIdAndApplicationType(call.getId(), type)
                            .orElseThrow();
                    return new ApplicationResponses.OpenCall(call.getId(), call.getName(), call.getPeriod().getId(),
                            call.getPeriod().getName(), call.getOpensOn(), call.getClosesOn(), call.getDurationMonths(), type, call.getApplicationTypes(),
                            DynamicFormResponses.Version.from(assigned.getFormVersion()));
                }).toList();
    }

    @Transactional
    public ApplicationResponses.Application create(ApplicationRequests.Create request, UUID studentId) {
        var call = calls.findById(request.callId()).orElseThrow(() -> notFound("Convocatoria no encontrada"));
        ensureOpen(call.getStatus(), call.getOpensOn(), call.getClosesOn());
        var student = users.findById(studentId).orElseThrow(() -> notFound("Alumno no encontrado"));
        var period = call.getPeriod();
        if (applications.existsByStudentIdAndPeriodId(studentId, period.getId()) || grants.existsByStudentIdAndPeriodId(studentId, period.getId())) {
            throw conflict("Solo puedes presentar una solicitud por periodo semestral");
        }
        var type = applicationTypeFor(period.getStartDate(), studentId);
        if (!call.getApplicationTypes().contains(type)) throw badRequest("Esta convocatoria no acepta tu modalidad de solicitud");
        var assignment = callForms.findFirstByCallIdAndApplicationType(call.getId(), type)
                .orElseThrow(() -> badRequest("La convocatoria no tiene formulario configurado para esta modalidad"));
        if (assignment.getFormVersion().getForm().getPurpose() != FormPurpose.APPLICATION) throw badRequest("El formulario asignado no es un formulario de solicitud");
        try {
            return response(applications.saveAndFlush(new ScholarshipApplication(student, call, type, assignment.getFormVersion())));
        } catch (DataIntegrityViolationException exception) {
            throw conflict("Solo puedes presentar una solicitud por periodo semestral");
        }
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponses.Application> mine(UUID studentId) {
        return applications.findAllByStudentIdOrderByCreatedAtDesc(studentId).stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public ApplicationResponses.Application getMine(UUID id, UUID studentId) { return response(owned(id, studentId)); }

    @Transactional
    public ApplicationResponses.Application saveAnswers(UUID id, ApplicationRequests.Answers request, UUID studentId) {
        var application = editable(id, studentId);
        var fields = application.getFormVersion().getFields();
        var fieldByKey = new HashMap<String, com.zigzag.sizz.scholarship.model.ScholarshipFormField>();
        fields.forEach(field -> fieldByKey.put(field.getKey(), field));
        for (var entry : request.answers().entrySet()) {
            var field = fieldByKey.get(entry.getKey());
            if (field == null) throw badRequest("La respuesta contiene un campo que no pertenece al formulario");
            if (isFile(field.getType())) throw badRequest("Los documentos se cargan con la ruta de archivos del campo");
            validateAnswer(field, entry.getValue());
        }
        answers.deleteAllByApplicationId(id);
        answers.flush();
        request.answers().forEach((key, value) -> answers.save(new ScholarshipApplicationAnswer(application, key, writeJson(value))));
        if (!complete(application, request.answers())) application.updateReviewStatus(ApplicationStatus.DRAFT);
        else if (application.getStatus() == ApplicationStatus.VALIDATED) application.updateReviewStatus(ApplicationStatus.SUBMITTED);
        return response(application);
    }

    @Transactional
    public ApplicationResponses.File upload(UUID applicationId, String fieldKey, MultipartFile upload, UUID studentId) {
        return upload(applicationId, fieldKey, upload, studentId, true);
    }

    @Transactional
    public ApplicationResponses.File upload(UUID applicationId, String fieldKey, MultipartFile upload, UUID studentId, boolean replaceExisting) {
        var application = editable(applicationId, studentId);
        var field = application.getFormVersion().getFields().stream().filter(value -> value.getKey().equals(fieldKey)).findFirst()
                .orElseThrow(() -> notFound("Campo de documento no encontrado"));
        if (!isFile(field.getType())) throw badRequest("Este campo no admite archivos");
        if (upload == null || upload.isEmpty()) throw badRequest("Selecciona un archivo para cargar");
        long limit = Math.min(field.getMaxFileBytes() == null ? 10L * 1024 * 1024 : field.getMaxFileBytes(), 20L * 1024 * 1024);
        if (upload.getSize() > limit) throw badRequest("El archivo supera el tamaño máximo permitido");
        byte[] bytes;
        try { bytes = upload.getBytes(); } catch (IOException exception) { throw badRequest("No se pudo leer el archivo"); }
        DetectedType type = detect(bytes);
        boolean allowed = type != null && field.getAllowedFileTypes().stream().anyMatch(allowedType ->
                (allowedType == AllowedFileType.PDF && type.pdf) || (allowedType == AllowedFileType.IMAGE && type.image));
        if (!allowed) {
            throw badRequest("El contenido del archivo no corresponde al tipo solicitado por el formulario");
        }
        String key = StorageKeyGenerator.generateKey("SCH", studentId, type.extension);
        try {
            storage.upload(key, bytes, type.mediaType);
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo guardar el archivo", exception);
        }
        if (replaceExisting) {
            files.deleteByApplicationIdAndFieldKey(applicationId, fieldKey);
            files.flush();
        }
        String original = safeName(upload.getOriginalFilename());
        var saved = files.save(new ScholarshipApplicationFile(application, fieldKey, key, original, type.mediaType, bytes.length));
        if (application.getStatus() == ApplicationStatus.VALIDATED || application.getStatus() == ApplicationStatus.DOCUMENTS_INCOMPLETE) {
            application.updateReviewStatus(ApplicationStatus.SUBMITTED);
        }
        return ApplicationResponses.File.from(saved);
    }

    @Transactional
    public List<ApplicationResponses.File> uploadMultiple(UUID applicationId, String fieldKey, List<MultipartFile> uploads, UUID studentId) {
        if (uploads == null || uploads.isEmpty()) {
            throw badRequest("Selecciona al menos un archivo para cargar");
        }
        List<ApplicationResponses.File> savedFiles = new ArrayList<>();
        for (MultipartFile upload : uploads) {
            if (upload != null && !upload.isEmpty()) {
                savedFiles.add(upload(applicationId, fieldKey, upload, studentId, false));
            }
        }
        if (savedFiles.isEmpty()) {
            throw badRequest("Ningún archivo válido fue proporcionado");
        }
        return savedFiles;
    }

    @Transactional
    public void deleteFile(UUID applicationId, UUID fileId, UUID studentId) {
        var application = editable(applicationId, studentId);
        var file = files.findByIdAndApplicationId(fileId, application.getId())
                .orElseThrow(() -> notFound("Archivo no encontrado"));
        try {
            storage.delete(file.getStorageKey());
        } catch (Exception ignored) {
            // Ignorar fallo de borrado en storage físico si ya no existe
        }
        files.delete(file);
        files.flush();
        if (application.getSubmittedAt() != null && application.getStatus() != ApplicationStatus.DRAFT) {
            refreshReviewStatus(application);
        }
    }

    @Transactional(readOnly = true)
    public ResponseEntity<Resource> view(UUID applicationId, UUID fileId, UUID userId, boolean admin) {
        var application = admin ? applications.findById(applicationId).orElseThrow(() -> notFound("Solicitud no encontrada")) : owned(applicationId, userId);
        var file = files.findByIdAndApplicationId(fileId, application.getId()).orElseThrow(() -> notFound("Archivo no encontrado"));
        Resource resource;
        try {
            resource = storage.download(file.getStorageKey());
        } catch (IllegalArgumentException e) {
            throw notFound("Archivo no encontrado");
        }
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.getMediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.getOriginalName().replace("\"", "") + "\"")
                .body(resource);
    }

    @Transactional(readOnly = true)
    public ResponseEntity<Resource> download(UUID applicationId, UUID fileId, UUID userId, boolean admin) {
        return view(applicationId, fileId, userId, admin);
    }

    @Transactional
    public ApplicationResponses.Application submit(UUID id, UUID studentId) {
        var application = editable(id, studentId);
        if (!complete(application, answerMap(id))) throw badRequest("Completa todos los campos y documentos obligatorios antes de enviar");
        application.submit();
        refreshReviewStatus(application);
        return response(application);
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponses.AdminApplication> listForCall(UUID callId) {
        if (!calls.existsById(callId)) throw notFound("Convocatoria no encontrada");
        return applications.findAllByCallIdOrderByCreatedAtAsc(callId).stream().map(application ->
                new ApplicationResponses.AdminApplication(response(application), application.getStudent().getId(),
                        application.getStudent().getEmail(), application.getStudent().getFirstName(), application.getStudent().getLastName())).toList();
    }

    @Transactional
    public ApplicationResponses.Application reviewFile(UUID applicationId, UUID fileId, ApplicationReviewRequest request) {
        var application = applications.findByIdForUpdate(applicationId).orElseThrow(() -> notFound("Solicitud no encontrada"));
        if (application.getSubmittedAt() == null || application.getStatus() == ApplicationStatus.DRAFT
                || application.getStatus() == ApplicationStatus.REJECTED || application.getStatus() == ApplicationStatus.AWARDED) {
            throw badRequest("Solo se pueden revisar documentos de una solicitud entregada");
        }
        var file = files.findByIdAndApplicationId(fileId, applicationId).orElseThrow(() -> notFound("Archivo no encontrado"));
        if (request.status() == ApplicationFileStatus.PENDING) throw badRequest("El archivo debe marcarse como aprobado o rechazado");
        if (request.status() == ApplicationFileStatus.REJECTED && (request.comment() == null || request.comment().isBlank())) {
            throw badRequest("Indica qué debe corregir el alumno en el documento rechazado");
        }
        file.review(request.status(), request.comment());
        refreshReviewStatus(application);
        return response(application);
    }

    private boolean complete(ScholarshipApplication application, Map<String, Object> current) {
        for (var field : application.getFormVersion().getFields()) {
            var value = current.get(field.getKey());
            if (field.isRequired()) {
                if (isFile(field.getType())) {
                    if (!files.existsByApplicationIdAndFieldKey(application.getId(), field.getKey())) return false;
                } else if (value == null || value instanceof String text && text.isBlank()
                        || value instanceof List<?> selected && selected.isEmpty()) return false;
            }
            if (!isFile(field.getType())) validateAnswer(field, value);
        }
        return true;
    }

    private void refreshReviewStatus(ScholarshipApplication application) {
        if (!complete(application, answerMap(application.getId()))) {
            application.updateReviewStatus(ApplicationStatus.DRAFT);
            return;
        }
        var currentFiles = files.findAllByApplicationId(application.getId());
        boolean rejected = currentFiles.stream().anyMatch(file -> file.getStatus() == ApplicationFileStatus.REJECTED);
        boolean approved = application.getFormVersion().getFields().stream()
                .filter(field -> field.isRequired() && isFile(field.getType()))
                .allMatch(field -> {
                    var fieldFiles = currentFiles.stream().filter(file -> file.getFieldKey().equals(field.getKey())).toList();
                    return !fieldFiles.isEmpty() && fieldFiles.stream().allMatch(f -> f.getStatus() == ApplicationFileStatus.APPROVED);
                });
        application.updateReviewStatus(rejected ? ApplicationStatus.DOCUMENTS_INCOMPLETE
                : approved ? ApplicationStatus.VALIDATED : ApplicationStatus.SUBMITTED);
    }

    private ApplicationResponses.Application response(ScholarshipApplication application) {
        UUID id = application.getId();
        return ApplicationResponses.Application.from(application, answerMap(id), files.findAllByApplicationId(id));
    }
    private Map<String, Object> answerMap(UUID id) {
        Map<String, Object> values = new HashMap<>();
        answers.findAllByApplicationId(id).forEach(answer -> values.put(answer.getFieldKey(), readJson(answer.getAnswerJson())));
        return values;
    }
    private Object readJson(String value) {
        try { return json.readValue(value, Object.class); } catch (Exception exception) { throw new IllegalStateException("Stored application answer is not valid JSON", exception); }
    }
    private String writeJson(Object value) {
        try { return json.writeValueAsString(value); } catch (Exception exception) { throw badRequest("El formato de una respuesta no es válido"); }
    }

    public void validateAnswer(com.zigzag.sizz.scholarship.model.ScholarshipFormField field, Object value) {
        FormAnswerValidator.validate(field, value);
    }

    private ApplicationType applicationTypeFor(LocalDate periodStart, UUID studentId) {
        var previous = periods.findFirstByStartDateBeforeOrderByStartDateDesc(periodStart);
        boolean immediatePrior = previous.filter(value -> ChronoUnit.DAYS.between(value.getStartDate(), periodStart) <= 275).isPresent();
        return immediatePrior && grants.existsByStudentIdAndPeriodId(studentId, previous.get().getId()) ? ApplicationType.RENEWAL : ApplicationType.NEW_ENTRY;
    }
    private ScholarshipApplication editable(UUID id, UUID studentId) {
        var application = applications.findByIdForUpdate(id).filter(value -> value.getStudent().getId().equals(studentId))
                .orElseThrow(() -> notFound("Solicitud no encontrada"));
        ensureOpen(application.getCall().getStatus(), application.getCall().getOpensOn(), application.getCall().getClosesOn());
        if (application.getStatus() == ApplicationStatus.REJECTED || application.getStatus() == ApplicationStatus.AWARDED) throw badRequest("La solicitud ya no admite cambios");
        return application;
    }
    private ScholarshipApplication owned(UUID id, UUID studentId) {
        return applications.findByIdAndStudentId(id, studentId).orElseThrow(() -> notFound("Solicitud no encontrada"));
    }
    private void ensureOpen(CallStatus status, LocalDate opens, LocalDate closes) {
        if (status == CallStatus.PAUSED) throw badRequest("La convocatoria está pausada. Podrás continuar cuando se reanude.");
        LocalDate today = LocalDate.now();
        if (status != CallStatus.OPEN || today.isBefore(opens) || today.isAfter(closes)) throw badRequest("La convocatoria no está recibiendo solicitudes o ya cerró");
    }
    private boolean isFile(FormFieldType type) { return type == FormFieldType.FILE; }
    private String safeName(String name) {
        if (name == null || name.isBlank()) return "documento";
        String clean = name.replace('\\', '/');
        clean = clean.substring(clean.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "").replace('"', '_');
        return clean.length() > 255 ? clean.substring(clean.length() - 255) : clean;
    }
    private DetectedType detect(byte[] bytes) {
        if (bytes.length >= 5 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-') return new DetectedType(true, false, "application/pdf", ".pdf");
        if (bytes.length >= 8 && (bytes[0] & 255) == 137 && bytes[1] == 80 && bytes[2] == 78 && bytes[3] == 71) return new DetectedType(false, true, "image/png", ".png");
        if (bytes.length >= 3 && (bytes[0] & 255) == 255 && (bytes[1] & 255) == 216 && (bytes[2] & 255) == 255) return new DetectedType(false, true, "image/jpeg", ".jpg");
        if (bytes.length >= 6 && new String(bytes, 0, 3, java.nio.charset.StandardCharsets.US_ASCII).equals("GIF")) return new DetectedType(false, true, "image/gif", ".gif");
        if (bytes.length >= 12 && new String(bytes, 0, 4, java.nio.charset.StandardCharsets.US_ASCII).equals("RIFF") && new String(bytes, 8, 4, java.nio.charset.StandardCharsets.US_ASCII).equals("WEBP")) return new DetectedType(false, true, "image/webp", ".webp");
        return null;
    }
    private record DetectedType(boolean pdf, boolean image, String mediaType, String extension) {}
    private ResponseStatusException badRequest(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    private ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
}
