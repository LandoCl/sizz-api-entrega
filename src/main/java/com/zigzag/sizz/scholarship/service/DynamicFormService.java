package com.zigzag.sizz.scholarship.service;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.scholarship.api.DynamicFormRequests;
import com.zigzag.sizz.scholarship.api.DynamicFormResponses;
import com.zigzag.sizz.scholarship.model.ApplicationType;
import com.zigzag.sizz.scholarship.model.AllowedFileType;
import com.zigzag.sizz.scholarship.model.CallStatus;
import com.zigzag.sizz.scholarship.model.FormFieldType;
import com.zigzag.sizz.scholarship.model.FormPurpose;
import com.zigzag.sizz.scholarship.model.ScholarshipCallForm;
import com.zigzag.sizz.scholarship.model.ScholarshipDynamicForm;
import com.zigzag.sizz.scholarship.model.ScholarshipFormField;
import com.zigzag.sizz.scholarship.model.ScholarshipFormVersion;
import com.zigzag.sizz.scholarship.repository.ScholarshipCallFormRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipCallRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipDynamicFormRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipFormVersionRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipGrantRepository;
import com.zigzag.sizz.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
public class DynamicFormService {
    private final ScholarshipDynamicFormRepository forms;
    private final ScholarshipFormVersionRepository versions;
    private final ScholarshipCallFormRepository assignments;
    private final ScholarshipCallRepository calls;
    private final UserRepository users;
    private final ObjectMapper json;
    private final ScholarshipGrantRepository grants;

    public DynamicFormService(ScholarshipDynamicFormRepository forms, ScholarshipFormVersionRepository versions,
                              ScholarshipCallFormRepository assignments, ScholarshipCallRepository calls,
                              UserRepository users, ObjectMapper json, ScholarshipGrantRepository grants) {
        this.forms = forms;
        this.versions = versions;
        this.assignments = assignments;
        this.calls = calls;
        this.users = users;
        this.json = json;
        this.grants = grants;
    }

    @Transactional(readOnly = true)
    public List<DynamicFormResponses.Form> listForms() {
        return forms.findAll().stream().map(DynamicFormResponses.Form::from).toList();
    }

    @Transactional(readOnly = true)
    public DynamicFormResponses.Form getForm(UUID id) {
        return DynamicFormResponses.Form.from(forms.findById(id).orElseThrow(() -> notFound("Formulario no encontrado")));
    }

    @Transactional
    public DynamicFormResponses.Form setActive(UUID id, boolean active) {
        var form = forms.findById(id).orElseThrow(() -> notFound("Formulario no encontrado"));
        form.setActive(active);
        return DynamicFormResponses.Form.from(forms.save(form));
    }

    @Transactional
    public DynamicFormResponses.Form create(DynamicFormRequests.Create request, UUID adminId) {
        validateFields(request.fields(), request.purpose());
        var admin = users.findById(adminId).orElseThrow(() -> notFound("Administrador no encontrado"));
        var form = new ScholarshipDynamicForm(request.name(), request.purpose(), admin, Instant.now());
        form.addVersion(makeVersion(form, 1, request.fields()));
        return DynamicFormResponses.Form.from(forms.save(form));
    }

    @Transactional
    public DynamicFormResponses.Form addVersion(UUID formId, DynamicFormRequests.NewVersion request) {
        var form = forms.findById(formId).orElseThrow(() -> notFound("Formulario no encontrado"));
        validateFields(request.fields(), form.getPurpose());
        int next = versions.findFirstByFormIdOrderByVersionNumberDesc(formId).map(v -> v.getVersionNumber() + 1).orElse(1);
        form.addVersion(makeVersion(form, next, request.fields()));
        return DynamicFormResponses.Form.from(forms.save(form));
    }

    @Transactional(readOnly = true)
    public List<DynamicFormResponses.CallForm> listCallForms(UUID callId) {
        if (!calls.existsById(callId)) throw notFound("Convocatoria no encontrada");
        return assignments.findAllByCallId(callId).stream().map(DynamicFormResponses.CallForm::from).toList();
    }

    @Transactional
    public DynamicFormResponses.CallForm assign(UUID callId, DynamicFormRequests.Assign request) {
        var call = calls.findByIdForUpdate(callId).orElseThrow(() -> notFound("Convocatoria no encontrada"));
        var version = versions.findById(request.formVersionId()).orElseThrow(() -> notFound("Versión de formulario no encontrada"));
        if (!version.getForm().isActive()) throw badRequest("El formulario está deshabilitado");
        var purpose = version.getForm().getPurpose();
        if (purpose == FormPurpose.APPLICATION) {
            if (call.getStatus() != CallStatus.DRAFT && call.getStatus() != CallStatus.PAUSED) throw badRequest("Los formularios de solicitud solo se pueden configurar en borrador o pausa");
            ApplicationType type = request.applicationType();
            if (type == null || !call.getApplicationTypes().contains(type)) {
                throw badRequest("Indica una modalidad de solicitud habilitada en la convocatoria");
            }
            if (assignments.existsByCallIdAndApplicationType(callId, type)) throw conflict("Ya hay un formulario de solicitud para esta modalidad");
        } else {
            if (grants.existsByCallId(callId)) throw badRequest("Las evaluaciones se bloquean después de otorgar becas");
            if (request.applicationType() != null) throw badRequest("Las evaluaciones no llevan modalidad de solicitud");
            if (version.getFields().isEmpty() || version.getFields().stream()
                    .anyMatch(field -> field.getCorrectAnswerJson() == null || field.getScoreWeight() == null)) {
                throw badRequest("Las evaluaciones deben tener clave correcta y ponderación en cada pregunta");
            }
        }
        if (assignments.existsByCallIdAndFormVersionId(callId, version.getId())) throw conflict("Esta versión ya está asignada a la convocatoria");
        return DynamicFormResponses.CallForm.from(assignments.save(new ScholarshipCallForm(call, version, request.applicationType())));
    }

    private ScholarshipFormVersion makeVersion(ScholarshipDynamicForm form, int number, List<DynamicFormRequests.Field> fields) {
        var version = new ScholarshipFormVersion(form, number, Instant.now());
        fields.stream().sorted(java.util.Comparator.comparingInt(DynamicFormRequests.Field::sortOrder)).forEach(input -> {
            var options = input.options() == null ? List.<ScholarshipFormField.FieldOption>of()
                    : input.options().stream().map(option -> new ScholarshipFormField.FieldOption(option.value().trim(), option.label().trim())).toList();
            var fileTypes = input.allowedFileTypes() == null ? List.<AllowedFileType>of() : input.allowedFileTypes().stream().distinct().toList();
            Long maxBytes = input.maxFileBytes();
            if (input.type() == FormFieldType.FILE && maxBytes == null) maxBytes = 10L * 1024 * 1024;
            String correctAnswer = input.correctAnswer() == null ? null : writeJson(input.correctAnswer());
            BigDecimal weight = form.getPurpose() == FormPurpose.EXAM
                    ? (input.scoreWeight() == null ? BigDecimal.ONE : input.scoreWeight()) : null;
            version.addField(new ScholarshipFormField(version, input.key().trim(), input.label(), input.helpText(), input.type(),
                    input.required(), input.sortOrder(), input.minLength(), input.maxLength(), input.minValue(), input.maxValue(),
                    maxBytes, fileTypes, correctAnswer, weight, options));
        });
        return version;
    }

    private void validateFields(List<DynamicFormRequests.Field> fields, FormPurpose purpose) {
        var keys = new HashSet<String>();
        for (var field : fields) {
            if (!keys.add(field.key().trim())) throw badRequest("Los identificadores de campos no se pueden repetir");
            boolean choice = field.type() == FormFieldType.SINGLE_SELECT || field.type() == FormFieldType.MULTI_SELECT;
            var options = field.options() == null ? List.<DynamicFormRequests.Option>of() : field.options();
            var fileTypes = field.allowedFileTypes() == null ? List.<AllowedFileType>of() : field.allowedFileTypes();
            if (choice != !options.isEmpty()) throw badRequest("Los campos de selección requieren opciones y los demás no las admiten");
            if ((field.type() == FormFieldType.FILE) != !fileTypes.isEmpty()) throw badRequest("Los campos FILE requieren al menos un tipo de archivo permitido y los demás no lo admiten");
            if (options.stream().map(option -> option.value().trim()).distinct().count() != options.size()) throw badRequest("Las opciones de un campo no se pueden repetir");
            if (field.minLength() != null && field.maxLength() != null && field.minLength() > field.maxLength()) throw badRequest("La longitud mínima no puede superar la máxima");
            if (field.minValue() != null && field.maxValue() != null && field.minValue().compareTo(field.maxValue()) > 0) throw badRequest("El valor mínimo no puede superar el máximo");
            if (isFile(field.type()) && field.maxFileBytes() != null && field.maxFileBytes() > 20L * 1024 * 1024) throw badRequest("El tamaño máximo de archivo es 20 MB");
            if (purpose == FormPurpose.EXAM) {
                if (field.type() == FormFieldType.PARAGRAPH || field.type() == FormFieldType.FILE) throw badRequest("Los exámenes solo admiten preguntas que se puedan calificar automáticamente");
                if (field.correctAnswer() == null) throw badRequest("Cada pregunta de examen requiere correctAnswer");
                validateCorrectAnswer(field);
            } else if (field.correctAnswer() != null || field.scoreWeight() != null) {
                throw badRequest("correctAnswer y scoreWeight solo se usan en formularios EXAM");
            }
        }
    }

    private void validateCorrectAnswer(DynamicFormRequests.Field field) {
        if (field.correctAnswer() instanceof String answer && answer.isBlank()
                || field.correctAnswer() instanceof List<?> selected && selected.isEmpty()) {
            throw badRequest("La respuesta correcta no puede estar vacía");
        }
        FormAnswerValidator.validate(field, field.correctAnswer());
    }

    private String writeJson(Object value) {
        try { return json.writeValueAsString(value); }
        catch (Exception exception) { throw badRequest("La respuesta correcta no tiene un formato válido"); }
    }

    private boolean isFile(FormFieldType type) { return type == FormFieldType.FILE; }
    private ResponseStatusException badRequest(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    private ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
}
