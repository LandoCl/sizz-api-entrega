package com.zigzag.sizz.scholarship.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import com.zigzag.sizz.scholarship.api.DynamicFormRequests;
import com.zigzag.sizz.scholarship.model.AllowedFileType;
import com.zigzag.sizz.scholarship.model.FormFieldType;
import com.zigzag.sizz.scholarship.repository.*;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class HoppscotchFormExampleTest {
    @Test
    void publishedApplicationExampleDeserializesValidatesAndCreatesAFileField() throws Exception {
        var json = JsonMapper.builder().build();
        var collection = json.readTree(Files.readString(Path.of("docs/hoppscotch/SIZZ-API.postman_collection.json")));
        var body = findApplicationBody(collection);
        assertNotNull(body);
        var request = json.readValue(body, DynamicFormRequests.Create.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertTrue(factory.getValidator().validate(request).isEmpty());
        }
        var forms = mock(ScholarshipDynamicFormRepository.class);
        var users = mock(UserRepository.class);
        var user = new User("example@sizz.test", "Example", "Test", "hash", null, Instant.now());
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(forms.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var service = new DynamicFormService(forms, mock(ScholarshipFormVersionRepository.class),
                mock(ScholarshipCallFormRepository.class), mock(ScholarshipCallRepository.class), users, json, mock(ScholarshipGrantRepository.class));
        var form = service.create(request, user.getId());
        var file = form.versions().getFirst().fields().stream().filter(field -> field.key().equals("acta_nacimiento")).findFirst().orElseThrow();
        assertEquals(FormFieldType.FILE, file.type());
        assertEquals(List.of(AllowedFileType.PDF), file.allowedFileTypes());
        assertTrue(file.required());
        assertEquals(10485760L, file.maxFileBytes());
    }

    private static String findApplicationBody(tools.jackson.databind.JsonNode node) {
        if (node.isObject() && node.has("raw") && node.get("raw").isString()) {
            var raw = node.get("raw").asString();
            if (raw.contains("acta_nacimiento") && raw.contains("APPLICATION")) return raw;
        }
        if (node.isObject() || node.isArray()) for (var child : node) {
            var result = findApplicationBody(child);
            if (result != null) return result;
        }
        return null;
    }
}
