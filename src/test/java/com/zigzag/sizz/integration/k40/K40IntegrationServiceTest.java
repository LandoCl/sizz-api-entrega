package com.zigzag.sizz.integration.k40;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import com.zigzag.sizz.scholarship.model.*;
import com.zigzag.sizz.scholarship.repository.ScholarshipGrantRepository;
import com.zigzag.sizz.scholarship.service.ScholarshipMonthlyHoursService;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.Test;

class K40IntegrationServiceTest {
    @Test
    void enrollmentStoresOneStableTerminalIdPerGuide() {
        var f = fixture();
        when(f.users.findById(f.student.getId())).thenReturn(Optional.of(f.student));
        when(f.users.findByK40UserId("12")).thenReturn(Optional.empty());
        when(f.grants.existsByStudentId(f.student.getId())).thenReturn(true);
        when(f.users.saveAndFlush(f.student)).thenReturn(f.student);

        var enrollment = f.service.assignTerminalId(f.student.getId(), "12");

        assertEquals("12", enrollment.terminalUserId());
        assertEquals("12", f.student.getK40UserId());
    }

    @Test
    void recordsOnlyFirstAndLastPunchAndRecalculatesTheMonth() {
        var f = fixture();
        f.student.assignK40UserId("12");
        when(f.users.findByK40UserId("12")).thenReturn(Optional.of(f.student));
        when(f.grants.findAllByStudent_Id(f.student.getId())).thenReturn(List.of(f.grant));
        when(f.grants.findByIdForUpdate(f.grant.getId())).thenReturn(Optional.of(f.grant));
        when(f.attendance.findForUpdate(f.grant.getId(), LocalDate.of(2027, 1, 12))).thenReturn(Optional.empty());
        var savedAttendance = new AtomicReference<GuideAttendance>();
        when(f.attendance.save(any())).thenAnswer(call -> {
            savedAttendance.set(call.getArgument(0));
            return savedAttendance.get();
        });
        when(f.attendance.findAllByGrantIdAndWorkDateBetween(eq(f.grant.getId()), any(), any()))
                .thenAnswer(call -> List.of(savedAttendance.get()));

        var result = f.service.recordDaily(new K40Requests.DailyPunches("12", LocalDate.of(2027, 1, 12),
                List.of(LocalTime.of(17, 0), LocalTime.of(9, 0), LocalTime.of(12, 0))));

        assertEquals(LocalTime.of(9, 0), result.firstPunch().toLocalTime());
        assertEquals(LocalTime.of(17, 0), result.lastPunch().toLocalTime());
        assertEquals(480, result.workedMinutes());
        assertEquals("RECORDED", result.status());
        verify(f.monthlyHours).recordClockHours(f.grant.getId(), 1, new BigDecimal("8.00"));
    }

    @Test
    void noMarksCountAsZeroAndOneMarkCreatesAnIncident() {
        var f = fixture();
        f.student.assignK40UserId("12");
        setupDaily(f, LocalDate.of(2027, 1, 13));
        var absent = f.service.recordDaily(new K40Requests.DailyPunches("12", LocalDate.of(2027, 1, 13), List.of()));
        assertEquals("ABSENT", absent.status());
        assertEquals(0, absent.workedMinutes());

        setupDaily(f, LocalDate.of(2027, 1, 14));
        var incident = f.service.recordDaily(new K40Requests.DailyPunches("12", LocalDate.of(2027, 1, 14),
                List.of(LocalTime.of(9, 5))));
        assertEquals("INCIDENT", incident.status());
        assertEquals(0, incident.workedMinutes());
        verify(f.monthlyHours, times(2)).recordClockHours(f.grant.getId(), 1, new BigDecimal("0.00"));
    }

    @Test
    void administratorCanResolveMissingExitWithHoursOrZero() {
        var f = fixture();
        var withHours = new GuideAttendance(f.grant, LocalDate.of(2027, 1, 20));
        withHours.recordPunches(List.of(LocalDate.of(2027, 1, 20).atTime(9, 0)));
        withHours.recordPunches(List.of(LocalDate.of(2027, 1, 20).atTime(9, 0), LocalDate.of(2027, 1, 20).atTime(16, 30)));
        assertEquals(GuideAttendanceStatus.INCIDENT, withHours.getStatus(), "El conector no debe resolver una incidencia automáticamente");
        withHours.resolve(LocalTime.of(16, 30), "No registró salida", f.student);
        assertEquals(450, withHours.getWorkedMinutes());
        assertEquals(GuideAttendanceStatus.RESOLVED_WITH_HOURS, withHours.getStatus());
        assertEquals(f.student.getId(), withHours.getResolvedById());
        assertNotNull(withHours.getResolvedAt());

        var withoutHours = new GuideAttendance(f.grant, LocalDate.of(2027, 1, 21));
        withoutHours.recordPunches(List.of(LocalDate.of(2027, 1, 21).atTime(9, 0)));
        withoutHours.resolve(null, "No justificó la salida", f.student);
        assertEquals(0, withoutHours.getWorkedMinutes());
        assertEquals(GuideAttendanceStatus.RESOLVED_ZERO, withoutHours.getStatus());
    }

    private static void setupDaily(Fixture f, LocalDate date) {
        when(f.users.findByK40UserId("12")).thenReturn(Optional.of(f.student));
        when(f.grants.findAllByStudent_Id(f.student.getId())).thenReturn(List.of(f.grant));
        when(f.grants.findByIdForUpdate(f.grant.getId())).thenReturn(Optional.of(f.grant));
        when(f.attendance.findForUpdate(f.grant.getId(), date)).thenReturn(Optional.empty());
        when(f.attendance.save(any())).thenAnswer(call -> call.getArgument(0));
        when(f.attendance.findAllByGrantIdAndWorkDateBetween(eq(f.grant.getId()), any(), any())).thenAnswer(call -> List.of());
    }

    @Test
    void activeGuideListingAndDailyReportsUseTheFundedMonthsIncludingMidMonthStart() {
        for (int day : List.of(1, 15)) {
            var f = fixture(day, 3);
            f.student.assignK40UserId("12");
            when(f.grants.findAllByPeriod_StartDateLessThanEqualAndPeriod_EndDateGreaterThanEqual(any(), any())).thenReturn(List.of(f.grant));
            assertEquals(1, f.service.activeGuides(LocalDate.of(2027, 3, 5)).size());
            assertTrue(f.service.activeGuides(LocalDate.of(2027, 4, 5)).isEmpty());
            assertTrue(f.service.activeGuides(LocalDate.of(2027, 1, day).minusDays(1)).isEmpty());
            setupDaily(f, LocalDate.of(2027, 3, 5));
            f.service.recordDaily(new K40Requests.DailyPunches("12", LocalDate.of(2027, 3, 5), List.of()));
            assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> f.service.recordDaily(
                    new K40Requests.DailyPunches("12", LocalDate.of(2027, 4, 5), List.of())));
            verify(f.monthlyHours).recordClockHours(f.grant.getId(), 3, new BigDecimal("0.00"));
        }
    }

    private static Fixture fixture() { return fixture(1, 6); }

    private static Fixture fixture(int day, int duration) {
        var users = mock(UserRepository.class);
        var grants = mock(ScholarshipGrantRepository.class);
        var attendance = mock(GuideAttendanceRepository.class);
        var monthlyHours = mock(ScholarshipMonthlyHoursService.class);
        var student = new User("guide@test", "Guía", "Prueba", "hash", null, java.time.Instant.now());
        var period = new ScholarshipPeriod("2027-1", LocalDate.of(2027, 1, day), LocalDate.of(2027, 6, 30));
        var category = new ScholarshipCategory("A", "A", new BigDecimal("2500"), new BigDecimal("60"));
        var call = new ScholarshipCall(period, "Convocatoria", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31),
                duration, new BigDecimal("100000"), Set.of(ApplicationType.NEW_ENTRY), Set.of(category));
        var grant = new ScholarshipGrant(call, student, category, student);
        return new Fixture(new K40IntegrationService(users, grants, attendance, monthlyHours), users, grants,
                attendance, monthlyHours, student, grant);
    }

    private record Fixture(K40IntegrationService service, UserRepository users, ScholarshipGrantRepository grants,
                           GuideAttendanceRepository attendance, ScholarshipMonthlyHoursService monthlyHours,
                           User student, ScholarshipGrant grant) {}
}
