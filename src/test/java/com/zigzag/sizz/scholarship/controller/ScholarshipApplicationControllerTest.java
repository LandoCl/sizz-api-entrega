package com.zigzag.sizz.scholarship.controller;

import static org.mockito.Mockito.*;

import java.util.UUID;
import com.zigzag.sizz.scholarship.service.ScholarshipApplicationService;
import com.zigzag.sizz.user.model.Role;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.springframework.security.oauth2.jwt.Jwt;

class ScholarshipApplicationControllerTest {
    @ParameterizedTest
    @EnumSource(Role.class)
    @NullSource
    void onlyAdminAndScholarshipManagerCanDownloadOtherApplicantsDocuments(Role role) {
        var service = mock(ScholarshipApplicationService.class);
        var jwt = mock(Jwt.class);
        var userId = UUID.randomUUID();
        var applicationId = UUID.randomUUID();
        var fileId = UUID.randomUUID();
        when(jwt.getClaimAsString("uid")).thenReturn(userId.toString());
        when(jwt.getClaimAsString("role")).thenReturn(role == null ? null : role.name());

        new ScholarshipApplicationController(service).download(applicationId, fileId, jwt);

        verify(service).download(applicationId, fileId, userId,
                role == Role.ADMIN || role == Role.SCHOLARSHIP_MANAGER);
    }
}
