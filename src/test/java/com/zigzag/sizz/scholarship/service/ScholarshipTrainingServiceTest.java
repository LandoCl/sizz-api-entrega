package com.zigzag.sizz.scholarship.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.zigzag.sizz.scholarship.api.TrainingRequests;
import com.zigzag.sizz.scholarship.model.CallStatus;
import com.zigzag.sizz.scholarship.model.ScholarshipCall;
import com.zigzag.sizz.scholarship.model.ScholarshipTrainingSession;
import com.zigzag.sizz.scholarship.repository.*;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ScholarshipTrainingServiceTest {
    private final ScholarshipCallRepository calls = mock(ScholarshipCallRepository.class);
    private final ScholarshipTrainingSessionRepository sessions = mock(ScholarshipTrainingSessionRepository.class);
    private final ScholarshipTrainingAttendanceRepository attendance = mock(ScholarshipTrainingAttendanceRepository.class);
    private final ScholarshipGrantRepository grants = mock(ScholarshipGrantRepository.class);
    private final ScholarshipTrainingService service = new ScholarshipTrainingService(calls, sessions,
            attendance, grants, mock(UserRepository.class));

    @Test
    void configuredRequiresAtLeastOneSessionAndExactlyOneHundredPercent() {
        UUID callId = UUID.randomUUID();
        when(sessions.findAllByCallIdOrderByName(callId)).thenReturn(List.of());
        assertFalse(service.configuredForCall(callId));

        when(sessions.findAllByCallIdOrderByName(callId)).thenReturn(List.of(session("60"), session("40.000")));
        assertTrue(service.configuredForCall(callId));

        when(sessions.findAllByCallIdOrderByName(callId)).thenReturn(List.of(session("99.99")));
        assertFalse(service.configuredForCall(callId));
    }

    @Test
    void refusesSessionWhenWeightsWouldExceedOneHundred() {
        UUID callId = UUID.randomUUID();
        var call = mock(ScholarshipCall.class);
        when(call.getStatus()).thenReturn(CallStatus.DRAFT);
        when(calls.findByIdForUpdate(callId)).thenReturn(Optional.of(call));
        when(sessions.findAllByCallIdOrderByName(callId)).thenReturn(List.of(session("80")));

        var error = assertThrows(ResponseStatusException.class, () -> service.create(callId,
                new TrainingRequests.Session("Operativa", new BigDecimal("20.001"))));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(sessions, never()).save(any());
    }

    @Test
    void configuresTrainingAfterPublicationAndClosingBeforeAttendanceOrAwards() {
        for (var status : List.of(CallStatus.OPEN, CallStatus.CLOSED)) {
            UUID id = UUID.randomUUID();
            var call = mock(ScholarshipCall.class);
            when(call.getId()).thenReturn(id);
            when(call.getStatus()).thenReturn(status);
            when(calls.findByIdForUpdate(id)).thenReturn(Optional.of(call));
            when(sessions.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
            assertEquals(new BigDecimal("100"), service.create(id, new TrainingRequests.Session("Inducción", new BigDecimal("100"))).weight());
            when(grants.existsByCallId(id)).thenReturn(true);
            assertThrows(ResponseStatusException.class, () -> service.create(id, new TrainingRequests.Session("Extra", BigDecimal.ONE)));
            when(grants.existsByCallId(id)).thenReturn(false);
            when(attendance.findAllBySessionCallId(id)).thenReturn(List.of(mock(com.zigzag.sizz.scholarship.model.ScholarshipTrainingAttendance.class)));
            assertThrows(ResponseStatusException.class, () -> service.create(id, new TrainingRequests.Session("Extra", BigDecimal.ONE)));
        }
    }

    @Test
    void cannotStartAttendanceUntilTrainingWeightsSumOneHundred() {
        var call = mock(ScholarshipCall.class);
        var callId = UUID.randomUUID();
        when(call.getId()).thenReturn(callId);
        when(call.getStatus()).thenReturn(CallStatus.OPEN);
        var session = new ScholarshipTrainingSession(call, "Inducción", BigDecimal.TEN);
        when(sessions.findCallIdById(session.getId())).thenReturn(Optional.of(callId));
        when(calls.findByIdForUpdate(callId)).thenReturn(Optional.of(call));
        when(sessions.findById(session.getId())).thenReturn(Optional.of(session));
        when(sessions.findAllByCallIdOrderByName(callId)).thenReturn(List.of(session));
        assertThrows(ResponseStatusException.class, () -> service.present(session.getId(), UUID.randomUUID(), UUID.randomUUID()));
        verify(attendance, never()).save(any());
    }

    private static ScholarshipTrainingSession session(String weight) {
        return new ScholarshipTrainingSession(mock(ScholarshipCall.class), "Capacitación", new BigDecimal(weight));
    }
}
