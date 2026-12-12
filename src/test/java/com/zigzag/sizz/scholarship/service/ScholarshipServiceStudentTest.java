package com.zigzag.sizz.scholarship.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import com.zigzag.sizz.scholarship.model.*;
import com.zigzag.sizz.scholarship.repository.*;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.Test;

class ScholarshipServiceStudentTest {
    @Test
    void listsOnlyGrantsReturnedForAuthenticatedStudent() {
        var grants = mock(ScholarshipGrantRepository.class);
        var service = new ScholarshipService(mock(ScholarshipPeriodRepository.class), mock(ScholarshipCategoryRepository.class),
                mock(ScholarshipCallRepository.class), grants, mock(UserRepository.class), mock(ScholarshipCallFormRepository.class),
                mock(ScholarshipApplicationRepository.class), mock(ScholarshipTrainingService.class), mock(ScholarshipMeritService.class));
        var student = new User("student@test", "Student", "One", "hash", null, Instant.now());
        var period = new ScholarshipPeriod("P", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30));
        var category = new ScholarshipCategory("A", "A", new BigDecimal("2500"), new BigDecimal("60"));
        var call = new ScholarshipCall(period, "Call", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1),
                6, new BigDecimal("20000"), Set.of(ApplicationType.NEW_ENTRY), Set.of(category));
        var grant = new ScholarshipGrant(call, student, category, student);
        when(grants.findAllByStudent_IdOrderByAwardedAtDesc(student.getId())).thenReturn(List.of(grant));

        var result = service.listMyGrants(student.getId());

        assertEquals(1, result.size());
        assertEquals(grant.getId(), result.getFirst().id());
        assertEquals(student.getId(), result.getFirst().studentId());
        verify(grants).findAllByStudent_IdOrderByAwardedAtDesc(student.getId());
    }
}
