package com.zigzag.sizz.events.service;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.zigzag.sizz.events.dto.EventFormField;
import com.zigzag.sizz.events.dto.EventFormRequest;
import com.zigzag.sizz.events.dto.EventFormResponse;
import com.zigzag.sizz.events.dto.ParticipantResponse;
import com.zigzag.sizz.events.model.EventFormFieldType;
import com.zigzag.sizz.events.model.EventStatus;
import com.zigzag.sizz.events.model.FormField;
import com.zigzag.sizz.events.model.ParticipantAnswer;
import com.zigzag.sizz.events.model.RegistrationForm;
import com.zigzag.sizz.events.repository.EventRepository;
import com.zigzag.sizz.events.repository.FormFieldRepository;
import com.zigzag.sizz.events.repository.ParticipantAnswerRepository;
import com.zigzag.sizz.events.repository.RegistrationFormRepository;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class EventFormService {

    // evita respuestas grandes
    private static final int SHORT_TEXT_MAX = 300;
    private static final int LONG_TEXT_MAX = 2000;
    private static final long MAX_DOCUMENT_TOTAL_BYTES = 30L * 1024 * 1024;
    private static final TypeReference<List<String>> OPTIONS_TYPE = new TypeReference<>() {
    };
    private static final String FORM_CHANGED = "El formulario de inscripción cambió. Recarga la página e inténtalo de nuevo.";

    private final EventService eventService;
    private final EventRepository eventRepository;
    private final RegistrationFormRepository formRepository;
    private final FormFieldRepository fieldRepository;
    private final ParticipantAnswerRepository answerRepository;
    private final ObjectMapper json;
    private final EventDocumentStorage documentStorage;

    public EventFormService(EventService eventService, EventRepository eventRepository,
            RegistrationFormRepository formRepository, FormFieldRepository fieldRepository,
            ParticipantAnswerRepository answerRepository, ObjectMapper json, EventDocumentStorage documentStorage) {
        this.eventService = eventService;
        this.eventRepository = eventRepository;
        this.formRepository = formRepository;
        this.fieldRepository = fieldRepository;
        this.answerRepository = answerRepository;
        this.json = json;
        this.documentStorage = documentStorage;
    }

    @Transactional(readOnly = true)
    public EventFormResponse getPublic(UUID eventId) {
        if (!eventService.isPublished(eventId)) {
            throw notFound("El evento no existe.");
        }
        return current(eventId);
    }

    @Transactional(readOnly = true)
    public EventFormResponse getManage(UUID eventId) {
        if (!eventRepository.existsById(eventId)) {
            throw notFound("El evento no existe.");
        }
        return current(eventId);
    }

    @Transactional
    public EventFormResponse save(UUID eventId, EventFormRequest request) {
        var event = eventService.findForUpdateOrThrow(eventId);
        if (event.getStatus() == EventStatus.CLOSED || event.getStatus() == EventStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un evento cerrado o cancelado ya no se puede editar.");
        }
        List<EventFormField> fields = normalize(request.fields());

        var form = formRepository.findByEventId(eventId)
                .orElseGet(() -> formRepository.save(new RegistrationForm(eventId)));
        Map<UUID, FormField> current = fieldRepository.findByFormIdAndActiveTrueOrderByFieldOrder(form.getId())
                .stream()
                .collect(Collectors.toMap(FormField::getId, Function.identity()));

        List<FormField> saved = new ArrayList<>();
        for (int order = 0; order < fields.size(); order++) {
            EventFormField data = fields.get(order);
            if (data.id() == null) {
                saved.add(fieldRepository.save(new FormField(form.getId(), order, data.label(), data.type(),
                        data.required(), data.helpText(), writeOptions(data.options()), data.maxLength())));
                continue;
            }
            FormField field = current.remove(data.id());
            if (field == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, FORM_CHANGED);
            }
            // cambiar el tipo dejaria respuestas que ya no cuadran con la pregunta
            if (field.getType() != data.type() && answerRepository.existsByFieldId(field.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "«" + field.getLabel() + "» ya tiene respuestas: no se puede cambiar su tipo.");
            }
            field.update(order, data.label(), data.type(), data.required(), data.helpText(),
                    writeOptions(data.options()), data.maxLength());
            saved.add(field);
        }

        // las que ya no vienen: con respuestas se desactivan, sin respuestas se borran
        for (FormField removed : current.values()) {
            if (answerRepository.existsByFieldId(removed.getId())) {
                removed.deactivate();
            } else {
                fieldRepository.delete(removed);
            }
        }
        return new EventFormResponse(saved.stream().map(this::toDto).toList());
    }

    // devuelve las respuestas ya en texto, listas para guardarse cuando exista el inscrito
    public ValidatedAnswers validateAnswers(UUID formId, Map<UUID, Object> answers, Map<UUID, MultipartFile> files) {
        Map<UUID, Object> values = answers == null ? Map.of() : answers;
        Map<UUID, FieldAnswer<String>> validated = new LinkedHashMap<>();
        Map<UUID, FieldAnswer<EventDocumentStorage.Document>> documents = new LinkedHashMap<>();
        Set<UUID> ids = new HashSet<>();
        Set<UUID> fileIds = new HashSet<>();
        long documentTotalBytes = 0;
        for (FormField field : fieldRepository.findByFormIdAndActiveTrueOrderByFieldOrder(formId)) {
            if (field.getType() == EventFormFieldType.FILE) {
                fileIds.add(field.getId());
                MultipartFile file = files.get(field.getId());
                if (file == null || file.isEmpty()) {
                    if (field.isRequired()) {
                        throw badRequest("«" + field.getLabel() + "» es obligatorio.");
                    }
                    continue;
                }
                documentTotalBytes += file.getSize();
                if (documentTotalBytes > MAX_DOCUMENT_TOTAL_BYTES) {
                    throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                            "Los documentos de la inscripción deben pesar como máximo 30 MB en total.");
                }
                documents.put(field.getId(), new FieldAnswer<>(field.getLabel(), toDocument(field, file)));
                continue;
            }
            ids.add(field.getId());
            Object value = values.get(field.getId());
            if (isEmpty(value)) {
                if (field.isRequired()) {
                    throw badRequest("«" + field.getLabel() + "» es obligatorio.");
                }
                continue;
            }
            validated.put(field.getId(), new FieldAnswer<>(field.getLabel(), toText(field, value)));
        }
        if (!ids.containsAll(values.keySet()) || !fileIds.containsAll(files.keySet())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, FORM_CHANGED);
        }
        return new ValidatedAnswers(validated, documents);
    }

    public void saveAnswers(UUID participantId, ValidatedAnswers answers) {
        List<ParticipantAnswer> rows = new ArrayList<>();
        answers.values().forEach((fieldId, answer) ->
                rows.add(new ParticipantAnswer(participantId, fieldId, answer.label(), answer.value())));
        List<String> keys = new ArrayList<>();
        try {
            answers.documents().forEach((fieldId, answer) -> {
                String key = documentStorage.save(answer.value());
                keys.add(key);
                rows.add(new ParticipantAnswer(participantId, fieldId, answer.label(), key));
            });
        } finally {
            documentStorage.deleteIfRolledBack(keys);
        }
        if (!rows.isEmpty()) {
            answerRepository.saveAll(rows);
        }
    }

    // Llave del documento que subió un inscrito; vacío si esa respuesta no es un documento
    public Optional<String> documentKey(UUID participantId, UUID fieldId) {
        return fieldRepository.findById(fieldId)
                .filter(field -> field.getType() == EventFormFieldType.FILE)
                .flatMap(field -> answerRepository.findByParticipantIdAndFieldId(participantId, fieldId))
                .map(ParticipantAnswer::getValue);
    }

    // respuestas de cada inscrito en el orden del formulario
    public Map<UUID, List<ParticipantResponse.Answer>> answersFor(UUID formId, Collection<UUID> participantIds) {
        if (participantIds.isEmpty()) {
            return Map.of();
        }
        List<FormField> fields = fieldRepository.findByFormIdOrderByFieldOrder(formId);
        Map<UUID, Map<UUID, ParticipantAnswer>> byParticipant = new HashMap<>();
        for (ParticipantAnswer answer : answerRepository.findByParticipantIdIn(participantIds)) {
            byParticipant.computeIfAbsent(answer.getParticipantId(), id -> new HashMap<>())
                    .put(answer.getFieldId(), answer);
        }

        Map<UUID, List<ParticipantResponse.Answer>> result = new HashMap<>();
        byParticipant.forEach((participantId, answers) -> result.put(participantId, fields.stream()
                .filter(field -> answers.containsKey(field.getId()))
                .map(field -> {
                    ParticipantAnswer answer = answers.get(field.getId());
                    return new ParticipantResponse.Answer(field.getId(), answer.getFieldLabel(),
                            display(field, answer.getValue()), field.getType() == EventFormFieldType.FILE);
                })
                .toList()));
        return result;
    }

    private EventFormResponse current(UUID eventId) {
        return formRepository.findByEventId(eventId)
                .map(form -> new EventFormResponse(fieldRepository.findByFormIdAndActiveTrueOrderByFieldOrder(form.getId())
                        .stream()
                        .map(this::toDto)
                        .toList()))
                .orElse(new EventFormResponse(List.of()));
    }

    private EventFormField toDto(FormField field) {
        return new EventFormField(field.getId(), field.getLabel(), field.getType(), field.isRequired(),
                readOptions(field.getOptionsJson()), field.getHelpText(), field.getMaxLength());
    }

    private List<EventFormField> normalize(List<EventFormField> fields) {
        Set<UUID> ids = new HashSet<>();
        List<EventFormField> normalized = new ArrayList<>();
        for (EventFormField field : fields) {
            if (field.id() != null && !ids.add(field.id())) {
                throw badRequest("Las preguntas no se pueden repetir.");
            }
            boolean choice = field.type() == EventFormFieldType.SELECT;
            List<String> options = field.options() == null ? List.of()
                    : field.options().stream().map(String::trim).toList();
            if (choice && options.isEmpty()) {
                throw badRequest("«" + field.label() + "» necesita opciones.");
            }
            if (!choice && !options.isEmpty()) {
                throw badRequest("Solo las listas llevan opciones.");
            }
            if (options.stream().distinct().count() != options.size()) {
                throw badRequest("«" + field.label() + "» tiene opciones repetidas.");
            }
            boolean text = field.type() == EventFormFieldType.SHORT_TEXT || field.type() == EventFormFieldType.LONG_TEXT;
            if (!text && field.maxLength() != null) {
                throw badRequest("El largo máximo solo aplica a campos de texto.");
            }
            normalized.add(new EventFormField(field.id(), field.label().trim(), field.type(), field.required(),
                    options, blankToNull(field.helpText()), field.maxLength()));
        }
        return normalized;
    }

    // valida seggn el tipo y lo deja como texto
    private String toText(FormField field, Object value) {
        String invalid = "«" + field.getLabel() + "» no es válido.";
        switch (field.getType()) {
            case SHORT_TEXT, LONG_TEXT -> {
                if (!(value instanceof String text)) {
                    throw badRequest(invalid);
                }
                int max = field.getMaxLength() != null ? field.getMaxLength()
                        : field.getType() == EventFormFieldType.SHORT_TEXT ? SHORT_TEXT_MAX : LONG_TEXT_MAX;
                if (text.length() > max) {
                    throw badRequest("«" + field.getLabel() + "» es demasiado largo.");
                }
                return text.trim();
            }
            case NUMBER -> {
                if (!(value instanceof Number number)) {
                    throw badRequest(invalid);
                }
                return number.toString();
            }
            case DATE -> {
                try {
                    return LocalDate.parse((String) value).toString();
                } catch (ClassCastException | DateTimeParseException exception) {
                    throw badRequest(invalid);
                }
            }
            case SELECT -> {
                if (!(value instanceof String choice) || !readOptions(field.getOptionsJson()).contains(choice)) {
                    throw badRequest(invalid);
                }
                return choice;
            }
            case CHECKBOX -> {
                if (!(value instanceof Boolean checked) || (field.isRequired() && !checked)) {
                    throw badRequest(field.isRequired() ? "Debes marcar «" + field.getLabel() + "»." : invalid);
                }
                return checked.toString();
            }
        }
        throw badRequest(invalid);
    }

    private String writeOptions(List<String> options) {
        return options.isEmpty() ? null : json.writeValueAsString(options);
    }

    private List<String> readOptions(String options) {
        return options == null ? List.of() : json.readValue(options, OPTIONS_TYPE);
    }

    private String display(FormField field, String value) {
        if (field.getType() == EventFormFieldType.CHECKBOX) {
            return Boolean.parseBoolean(value) ? "Sí" : "No";
        }
        return field.getType() == EventFormFieldType.FILE ? "Documento" : value;
    }

    private EventDocumentStorage.Document toDocument(FormField field, MultipartFile file) {
        if (file.getSize() > EventDocumentStorage.MAX_BYTES) {
            throw badRequest("«" + field.getLabel() + "» pesa más de 10 MB.");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw badRequest("No se pudo leer «" + field.getLabel() + "».");
        }
        var type = EventDocumentStorage.detect(bytes);
        if (type == null) {
            throw badRequest("«" + field.getLabel() + "» debe ser PDF, JPG, PNG o WEBP.");
        }
        return new EventDocumentStorage.Document(bytes, type);
    }

    private boolean isEmpty(Object value) {
        return value == null || value instanceof String text && text.isBlank();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    public record FieldAnswer<T>(String label, T value) {
    }

    public record ValidatedAnswers(Map<UUID, FieldAnswer<String>> values,
            Map<UUID, FieldAnswer<EventDocumentStorage.Document>> documents) {
    }
}
