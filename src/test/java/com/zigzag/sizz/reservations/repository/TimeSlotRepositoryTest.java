package com.zigzag.sizz.reservations.repository;

import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.catalog.repository.ActivityRepository;
import com.zigzag.sizz.reservations.model.TimeSlot;
import com.zigzag.sizz.reservations.model.TimeSlotAudit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:sizz_timeslot_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "security.jwt.secret=test-only-secret-for-sizz-ci-at-least-32-bytes",
        "security.jwt.access-token-ttl=15m",
        "security.jwt.refresh-token-ttl=30d",
        "integration.k40.api-key=test-k40-key"
})
class TimeSlotRepositoryTest {

    @Autowired
    private TimeSlotRepository timeSlotRepository;

    @Autowired
    private TimeSlotAuditRepository auditRepository;

    @Autowired
    private ActivityRepository activityRepository;

    private Activity activity1;
    private Activity activity2;

    @Test
    @Transactional
    void auditHistoryFiltersBySlotAndReturnsEmptyForSlotWithoutChanges() {
        LocalDate date = LocalDate.of(2026, 11, 1);
        Instant now = Instant.now();
        TimeSlot changed = timeSlotRepository.save(new TimeSlot(activity1, LocalTime.of(9, 0),
                LocalTime.of(10, 0), 20, 0, "CLOSED", now, date));
        TimeSlot unchanged = timeSlotRepository.save(new TimeSlot(activity2, LocalTime.of(9, 0),
                LocalTime.of(10, 0), 20, 0, "AVAILABLE", now, date));
        TimeSlotAudit audit = auditRepository.saveAndFlush(new TimeSlotAudit(changed, "STATUS_CHANGE", null, null, null));

        assertThat(auditRepository.findByTimeSlotIdOrderByCreatedAtDesc(changed.getId()))
                .extracting(TimeSlotAudit::getId).containsExactly(audit.getId());
        assertThat(auditRepository.findByTimeSlotIdOrderByCreatedAtDesc(unchanged.getId())).isEmpty();
    }

    @BeforeEach
    void setUp() {
        timeSlotRepository.deleteAll();
        activityRepository.deleteAll();

        Instant now = Instant.now();
        activity1 = activityRepository.save(new Activity("Actividad 1", "Desc 1", 60, true, now, now, "Tema 1", 5, 80));
        activity2 = activityRepository.save(new Activity("Actividad 2", "Desc 2", 45, true, now, now, "Tema 2", 8, 80));
    }

    @Test
    void findByActivityIdAndSlotDateAndStatus_filtersByActivityDateAndStatus() {
        LocalDate date1 = LocalDate.of(2026, 11, 1);
        LocalDate date2 = LocalDate.of(2026, 11, 2);
        Instant now = Instant.now();

        // Activity 1 - Date 1: AVAILABLE, CLOSED, FULL
        TimeSlot slot1 = timeSlotRepository.save(new TimeSlot(activity1, LocalTime.of(9, 0), LocalTime.of(10, 0), 20, 0, "AVAILABLE", now, date1));
        TimeSlot slot2 = timeSlotRepository.save(new TimeSlot(activity1, LocalTime.of(10, 0), LocalTime.of(11, 0), 20, 0, "CLOSED", now, date1));
        TimeSlot slot3 = timeSlotRepository.save(new TimeSlot(activity1, LocalTime.of(11, 0), LocalTime.of(12, 0), 20, 20, "FULL", now, date1));

        // Activity 1 - Date 2: AVAILABLE
        timeSlotRepository.save(new TimeSlot(activity1, LocalTime.of(9, 0), LocalTime.of(10, 0), 20, 0, "AVAILABLE", now, date2));

        // Activity 2 - Date 1: AVAILABLE
        timeSlotRepository.save(new TimeSlot(activity2, LocalTime.of(9, 0), LocalTime.of(10, 0), 15, 0, "AVAILABLE", now, date1));

        List<TimeSlot> results = timeSlotRepository.findByActivityIdAndSlotDateAndStatus(activity1.getId(), date1, "AVAILABLE");

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getId()).isEqualTo(slot1.getId());
        assertThat(results.get(0).getStatus()).isEqualTo("AVAILABLE");
        assertThat(results.get(0).getSlotDate()).isEqualTo(date1);
        assertThat(results.get(0).getActivity().getId()).isEqualTo(activity1.getId());
    }
}
