package com.zigzag.sizz.reservations.service;

import com.zigzag.sizz.catalog.repository.ActivityRepository;
import com.zigzag.sizz.reservations.dto.ReservationFormRequests;
import com.zigzag.sizz.reservations.dto.ReservationFormResponses;
import com.zigzag.sizz.reservations.model.ReservationForm;
import com.zigzag.sizz.reservations.model.ReservationFormFieldType;
import com.zigzag.sizz.reservations.model.ReservationFormVersion;
import com.zigzag.sizz.reservations.repository.ReservationFormRepository;
import com.zigzag.sizz.reservations.repository.ReservationFormVersionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class ReservationFormService {
    private static final TypeReference<List<ReservationFormRequests.Section>> SECTIONS_TYPE = new TypeReference<>() { };
    private static final TypeReference<Map<String, Object>> ANSWERS_TYPE = new TypeReference<>() { };

    private final ReservationFormRepository forms;
    private final ReservationFormVersionRepository versions;
    private final ActivityRepository activities;
    private final ObjectMapper json;

    public ReservationFormService(ReservationFormRepository forms, ReservationFormVersionRepository versions,
                                  ActivityRepository activities, ObjectMapper json) {
        this.forms = forms;
        this.versions = versions;
        this.activities = activities;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public List<ReservationFormResponses.Form> list() {
        return forms.findAllByOrderByUpdatedAtDesc().stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public ReservationFormResponses.Form get(UUID id) {
        return response(requireForm(id));
    }

    @Transactional(readOnly = true)
    public ReservationFormResponses.Version active(UUID activityId) {
        ReservationForm form = findApplicableForm(activityId)
                .orElseThrow(() -> notFound("No hay un formulario activo para esta actividad"));
        return versions.findFirstByFormIdAndPublishedTrueOrderByVersionNumberDesc(form.getId())
                .map(this::versionResponse)
                .orElseThrow(() -> notFound("No hay una versión publicada para este formulario"));
    }

    @Transactional
    public ReservationFormResponses.Form create(ReservationFormRequests.Form request, UUID actorId) {
        List<ReservationFormRequests.Section> sections = normalize(request.sections());
        validate(sections);
        validateActivity(request.activityId());
        ReservationForm form = forms.save(new ReservationForm(request.name().trim(), request.activityId(), actorId));
        versions.save(new ReservationFormVersion(form, 1, writeSections(sections)));
        return response(form);
    }

    @Transactional
    public ReservationFormResponses.Form update(UUID id, ReservationFormRequests.Form request) {
        List<ReservationFormRequests.Section> sections = normalize(request.sections());
        validate(sections);
        validateActivity(request.activityId());
        ReservationForm form = forms.findByIdForUpdate(id).orElseThrow(() -> notFound("Formulario no encontrado"));
        if (form.isActive() && !java.util.Objects.equals(form.getActivityId(), request.activityId())) {
            form.setActive(false);
        }
        form.update(request.name().trim(), request.activityId());
        List<ReservationFormVersion> existing = versions.findByFormIdOrderByVersionNumberDesc(id);
        ReservationFormVersion latest = existing.isEmpty() ? null : existing.getFirst();
        if (latest != null && !latest.isPublished()) {
            latest.updateDraft(writeSections(sections));
        } else {
            int nextVersion = latest == null ? 1 : latest.getVersionNumber() + 1;
            versions.save(new ReservationFormVersion(form, nextVersion, writeSections(sections)));
        }
        return response(forms.save(form));
    }

    @Transactional
    public ReservationFormResponses.Form publish(UUID id) {
        ReservationForm form = forms.findByIdForUpdate(id).orElseThrow(() -> notFound("Formulario no encontrado"));
        lockActivityScope(form.getActivityId());
        List<ReservationFormVersion> formVersions = versions.findByFormIdOrderByVersionNumberDesc(id);
        if (formVersions.isEmpty()) throw conflict("El formulario no tiene una versión para publicar");
        ReservationFormVersion latest = formVersions.getFirst();
        if (!latest.isPublished()) latest.publish();
        for (ReservationForm other : findSameScopeActive(form)) {
            if (!other.getId().equals(form.getId())) other.setActive(false);
        }
        forms.flush();
        form.setActive(true);
        versions.save(latest);
        try {
            forms.save(form);
            forms.flush();
        } catch (DataIntegrityViolationException exception) {
            throw conflict("Ya existe un formulario activo para este alcance");
        }
        return response(form);
    }

    @Transactional
    public ReservationFormResponses.Form setActive(UUID id, boolean active) {
        ReservationForm form = forms.findByIdForUpdate(id).orElseThrow(() -> notFound("Formulario no encontrado"));
        if (active && versions.findFirstByFormIdAndPublishedTrueOrderByVersionNumberDesc(id).isEmpty()) {
            throw conflict("No se puede activar un formulario sin una versión publicada");
        }
        if (active) {
            lockActivityScope(form.getActivityId());
            for (ReservationForm other : findSameScopeActive(form)) {
                if (!other.getId().equals(form.getId())) other.setActive(false);
            }
            forms.flush();
        }
        form.setActive(active);
        try {
            forms.save(form);
            forms.flush();
        } catch (DataIntegrityViolationException exception) {
            throw conflict("Ya existe un formulario activo para este alcance");
        }
        return response(form);
    }

    @Transactional(readOnly = true)
    public ValidatedAnswers validateAnswers(UUID activityId, UUID versionId, Map<String, Object> answers) {
        var applicable = findApplicableForm(activityId);
        if (applicable.isEmpty()) {
            if (versionId != null || (answers != null && !answers.isEmpty())) {
                throw badRequest("No hay formulario activo para esta actividad");
            }
            return new ValidatedAnswers(null, null);
        }

        ReservationForm form = applicable.get();
        ReservationFormVersion activeVersion = versions.findFirstByFormIdAndPublishedTrueOrderByVersionNumberDesc(form.getId())
                .orElseThrow(() -> conflict("El formulario activo no tiene una versión publicada"));
        if (!activeVersion.getId().equals(versionId)) {
            throw badRequest("La versión del formulario no corresponde a la versión publicada vigente");
        }
        if (answers == null) throw badRequest("Debes enviar las respuestas del formulario");
        List<ReservationFormRequests.Section> sections = readSections(activeVersion.getSchemaJson());
        validateAnswers(sections, answers);
        return new ValidatedAnswers(activeVersion.getId(), writeAnswers(answers));
    }

    @Transactional(readOnly = true)
    public ReservationFormResponses.Answers decodeAnswers(UUID reservationId, UUID versionId, String answersJson,
                                                            String privacyVersion, java.time.Instant acceptedAt) {
        Map<String, Object> answers = answersJson == null ? Map.of() : readAnswers(answersJson);
        return new ReservationFormResponses.Answers(reservationId, versionId, privacyVersion, acceptedAt, answers);
    }

    private void validateAnswers(List<ReservationFormRequests.Section> sections, Map<String, Object> answers) {
        Set<String> allowed = new HashSet<>();
        for (ReservationFormRequests.Section section : sections) {
            for (ReservationFormRequests.Field field : section.fields()) {
                allowed.add(field.id());
                Object value = answers.get(field.id());
                if (isEmpty(value)) {
                    if (field.required()) throw badRequest("El campo " + field.id() + " es obligatorio");
                    continue;
                }
                validateValue(field, value);
            }
        }
        if (!allowed.containsAll(answers.keySet())) throw badRequest("Se enviaron respuestas para campos que no existen");
    }

    private void validateValue(ReservationFormRequests.Field field, Object value) {
        try {
            switch (field.type()) {
                case SHORT_TEXT, LONG_TEXT, EMAIL, PHONE, DATE, TIME -> {
                    if (!(value instanceof String text)) throw badRequest("El campo " + field.id() + " debe ser texto");
                    if (field.type() == ReservationFormFieldType.EMAIL && !text.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                        throw badRequest("El campo " + field.id() + " debe tener formato de correo");
                    }
                    if (field.minLength() != null && text.length() < field.minLength()) throw badRequest("El campo " + field.id() + " es demasiado corto");
                    if (field.maxLength() != null && text.length() > field.maxLength()) throw badRequest("El campo " + field.id() + " es demasiado largo");
                    if (field.type() == ReservationFormFieldType.DATE) LocalDate.parse(text);
                    if (field.type() == ReservationFormFieldType.TIME) java.time.LocalTime.parse(text);
                }
                case NUMBER -> {
                    if (!(value instanceof Number number)) throw badRequest("El campo " + field.id() + " debe ser numérico");
                    BigDecimal decimal = new BigDecimal(number.toString());
                    if (field.minValue() != null && decimal.compareTo(field.minValue()) < 0) throw badRequest("El campo " + field.id() + " está por debajo del mínimo");
                    if (field.maxValue() != null && decimal.compareTo(field.maxValue()) > 0) throw badRequest("El campo " + field.id() + " supera el máximo");
                }
                case YES_NO, CHECKBOX -> {
                    if (!(value instanceof Boolean)) throw badRequest("El campo " + field.id() + " debe ser booleano");
                    if (field.type() == ReservationFormFieldType.CHECKBOX && field.required() && !Boolean.TRUE.equals(value)) {
                        throw badRequest("El campo " + field.id() + " debe estar marcado");
                    }
                }
                case SINGLE_SELECT -> {
                    if (!(value instanceof String choice) || !field.options().contains(choice)) {
                        throw badRequest("La opción del campo " + field.id() + " no es válida");
                    }
                }
                case MULTI_SELECT -> {
                    if (!(value instanceof List<?> choices) || choices.stream().anyMatch(v -> !(v instanceof String))
                            || choices.stream().distinct().count() != choices.size()
                            || choices.stream().anyMatch(v -> !field.options().contains(v))) {
                        throw badRequest("Las opciones del campo " + field.id() + " no son válidas");
                    }
                }
            }
        } catch (DateTimeParseException exception) {
            throw badRequest("El campo " + field.id() + " debe usar una fecha u hora ISO válida");
        } catch (NumberFormatException exception) {
            throw badRequest("El campo " + field.id() + " debe ser numérico");
        }
    }

    private void validate(List<ReservationFormRequests.Section> sections) {
        Set<String> sectionIds = new HashSet<>();
        Set<String> fieldIds = new HashSet<>();
        Set<Integer> sectionOrders = new HashSet<>();
        for (ReservationFormRequests.Section section : sections) {
            if (!sectionIds.add(section.id())) throw badRequest("Los IDs de sección no se pueden repetir");
            if (!sectionOrders.add(section.sortOrder())) throw badRequest("El orden de sección no se puede repetir");
            Set<Integer> fieldOrders = new HashSet<>();
            for (ReservationFormRequests.Field field : section.fields()) {
                if (!fieldIds.add(field.id())) throw badRequest("Los IDs de campo no se pueden repetir");
                if (!fieldOrders.add(field.sortOrder())) throw badRequest("El orden de los campos no se puede repetir dentro de una sección");
                boolean choice = field.type() == ReservationFormFieldType.SINGLE_SELECT
                        || field.type() == ReservationFormFieldType.MULTI_SELECT;
                List<String> options = field.options() == null ? List.of() : field.options();
                if (choice != !options.isEmpty()) throw badRequest("Los campos de selección requieren opciones exclusivas");
                if (options.stream().distinct().count() != options.size()) {
                    throw badRequest("No se pueden repetir opciones");
                }
                if (field.minLength() != null && field.maxLength() != null && field.minLength() > field.maxLength()) throw badRequest("La longitud mínima supera la máxima");
                if (field.minValue() != null && field.maxValue() != null && field.minValue().compareTo(field.maxValue()) > 0) throw badRequest("El mínimo supera el máximo");
                if (field.type() != ReservationFormFieldType.NUMBER && (field.minValue() != null || field.maxValue() != null)) throw badRequest("Los rangos numéricos sólo aplican a NUMBER");
                boolean text = switch (field.type()) {
                    case SHORT_TEXT, LONG_TEXT, EMAIL, PHONE -> true;
                    default -> false;
                };
                if (!text && (field.minLength() != null || field.maxLength() != null)) {
                    throw badRequest("Las longitudes sólo aplican a campos de texto");
                }
            }
        }
    }

    private List<ReservationFormRequests.Section> normalize(List<ReservationFormRequests.Section> sections) {
        if (sections == null) throw badRequest("El formulario requiere secciones");
        List<ReservationFormRequests.Section> normalized = new ArrayList<>();
        for (int sectionIndex = 0; sectionIndex < sections.size(); sectionIndex++) {
            ReservationFormRequests.Section section = sections.get(sectionIndex);
            if (section == null) throw badRequest("Las secciones no pueden ser nulas");
            List<ReservationFormRequests.Field> fields = new ArrayList<>();
            for (int fieldIndex = 0; fieldIndex < section.fields().size(); fieldIndex++) {
                ReservationFormRequests.Field field = section.fields().get(fieldIndex);
                if (field == null) throw badRequest("Los campos no pueden ser nulos");
                fields.add(new ReservationFormRequests.Field(field.id(), field.label(), field.type(), field.required(),
                        field.sortOrder() == null ? fieldIndex : field.sortOrder(),
                        field.options() == null ? List.of() : List.copyOf(field.options()), field.helpText(),
                        field.minLength(), field.maxLength(), field.minValue(), field.maxValue()));
            }
            fields.sort(Comparator.comparing(ReservationFormRequests.Field::sortOrder));
            normalized.add(new ReservationFormRequests.Section(section.id(), section.name(),
                    section.sortOrder() == null ? sectionIndex : section.sortOrder(), List.copyOf(fields)));
        }
        normalized.sort(Comparator.comparing(ReservationFormRequests.Section::sortOrder));
        return List.copyOf(normalized);
    }

    private List<ReservationForm> findSameScopeActive(ReservationForm form) {
        return form.getActivityId() == null ? forms.findByActiveTrueAndActivityIdIsNull()
                : forms.findByActivityIdAndActiveTrue(form.getActivityId());
    }

    private java.util.Optional<ReservationForm> findApplicableForm(UUID activityId) {
        List<ReservationForm> activityForms = activityId == null ? List.of() : forms.findByActivityIdAndActiveTrue(activityId);
        if (!activityForms.isEmpty()) return activityForms.stream().findFirst();
        return forms.findByActiveTrueAndActivityIdIsNull().stream().findFirst();
    }

    private void validateActivity(UUID activityId) {
        if (activityId != null && !activities.existsById(activityId)) throw notFound("Actividad no encontrada");
    }

    private void lockActivityScope(UUID activityId) {
        if (activityId != null && activities.findByIdForUpdate(activityId).isEmpty()) {
            throw notFound("Actividad no encontrada");
        }
    }

    private ReservationForm requireForm(UUID id) {
        return forms.findById(id).orElseThrow(() -> notFound("Formulario no encontrado"));
    }

    private ReservationFormResponses.Form response(ReservationForm form) {
        List<ReservationFormResponses.Version> formVersions = versions.findByFormIdOrderByVersionNumberDesc(form.getId())
                .stream().map(this::versionResponse).toList();
        List<ReservationFormRequests.Section> sections = formVersions.isEmpty()
                ? List.of() : formVersions.getFirst().sections();
        return new ReservationFormResponses.Form(form.getId(), form.getName(), form.getActivityId(), form.isActive(),
                form.getCreatedAt(), form.getUpdatedAt(), sections, formVersions);
    }

    private ReservationFormResponses.Version versionResponse(ReservationFormVersion version) {
        return new ReservationFormResponses.Version(version.getId(), version.getForm().getId(), version.getVersionNumber(), version.isPublished(),
                version.getCreatedAt(), version.getPublishedAt(), readSections(version.getSchemaJson()));
    }

    private String writeSections(List<ReservationFormRequests.Section> sections) {
        try { return json.writeValueAsString(sections); }
        catch (Exception exception) { throw badRequest("No se pudo guardar el esquema del formulario"); }
    }

    private List<ReservationFormRequests.Section> readSections(String value) {
        try { return json.readValue(value, SECTIONS_TYPE); }
        catch (Exception exception) { throw new IllegalStateException("El esquema guardado del formulario es inválido", exception); }
    }

    private String writeAnswers(Map<String, Object> answers) {
        try { return json.writeValueAsString(answers); }
        catch (Exception exception) { throw badRequest("Las respuestas no tienen un formato válido"); }
    }

    private Map<String, Object> readAnswers(String value) {
        try { return json.readValue(value, ANSWERS_TYPE); }
        catch (Exception exception) { throw new IllegalStateException("Las respuestas guardadas están dañadas", exception); }
    }

    private boolean isEmpty(Object value) {
        return value == null || value instanceof String text && text.isBlank()
                || value instanceof List<?> list && list.isEmpty();
    }

    private ResponseStatusException badRequest(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    private ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }

    public record ValidatedAnswers(UUID formVersionId, String answersJson) {
    }
}