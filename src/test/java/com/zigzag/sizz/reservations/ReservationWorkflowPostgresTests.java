package com.zigzag.sizz.reservations;

import com.zigzag.sizz.reservations.dto.ReservationRequest;
import com.zigzag.sizz.reservations.dto.RescheduleReservationRequest;
import com.zigzag.sizz.reservations.model.RequesterType;
import com.zigzag.sizz.reservations.service.ReservationNotificationService;
import com.zigzag.sizz.reservations.service.ReservationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=${SIZZ_TEST_POSTGRES_URL}",
        "spring.datasource.username=${SIZZ_TEST_POSTGRES_USER:}",
        "spring.datasource.password=${SIZZ_TEST_POSTGRES_PASSWORD:}",
        "spring.jpa.hibernate.ddl-auto=validate",
        "security.jwt.secret=test-only-secret-for-sizz-ci-at-least-32-bytes",
        "spring.mail.host=127.0.0.1",
        "spring.mail.port=1",
        "spring.mail.properties.mail.smtp.connectiontimeout=100",
        "spring.mail.properties.mail.smtp.timeout=100",
        "spring.mail.properties.mail.smtp.writetimeout=100",
        "sizz.storage.mode=local",
        "sizz.storage.local-path.official-documents=${java.io.tmpdir}/sizz-test-official-documents",
        "reservation.notifications.retry-delay-ms=3600000"
})
@EnabledIfEnvironmentVariable(named = "SIZZ_TEST_POSTGRES_URL", matches = ".+")
class ReservationWorkflowPostgresTests {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ReservationService reservations;
    @Autowired private ReservationNotificationService notifications;

    private UUID userId;
    private UUID formId;
    private UUID formVersionId;
    private UUID firstSlotId;
    private UUID secondSlotId;
    private UUID retryNotificationId;
    private final LocalDate firstDate = LocalDate.now().plusDays(10);

    @BeforeEach
    void seed() {
        userId = UUID.randomUUID();
        formId = UUID.randomUUID();
        formVersionId = UUID.randomUUID();
        firstSlotId = UUID.randomUUID();
        secondSlotId = UUID.randomUUID();
        retryNotificationId = UUID.randomUUID();

        jdbc.update("""
                INSERT INTO app_user (id, email, first_name, last_name, password_hash, role, created_at)
                VALUES (?, ?, 'Reservation', 'Test', 'hash', 'USER', CURRENT_TIMESTAMP)
                """, userId, userId + "@reservations.test");
        jdbc.update("INSERT INTO reservation_form (id, name, active, created_by) VALUES (?, 'Test form', true, ?)",
                formId, userId);
        jdbc.update("INSERT INTO reservation_form_version (id, form_id, version_number, schema_json, published, published_at) VALUES (?, ?, 1, '[]', true, CURRENT_TIMESTAMP)",
                formVersionId, formId);
        jdbc.update("""
                INSERT INTO time_slot (id, activity_id, slot_date, start_time, end_time, max_capacity, reserved_count, status)
                VALUES (?, NULL, ?, '10:00', '11:00', 1, 0, 'AVAILABLE'),
                       (?, NULL, ?, '10:00', '11:00', 10, 0, 'AVAILABLE')
                """, firstSlotId, firstDate, secondSlotId, firstDate.plusDays(1));
    }

    @AfterEach
    void clean() {
        jdbc.update("DELETE FROM reservation WHERE time_slot_id IN (?, ?)", firstSlotId, secondSlotId);
        jdbc.update("DELETE FROM reservation_form WHERE id = ?", formId);
        jdbc.update("DELETE FROM time_slot WHERE id IN (?, ?)", firstSlotId, secondSlotId);
        jdbc.update("DELETE FROM app_user WHERE id = ?", userId);
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void uploadedPdfAuthorizesDiscountWithoutManualFolioOrReason() {
        var reservation = createOnFirstSlot();
        var reviewer = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO app_user (id, email, first_name, last_name, password_hash, role, created_at)
                VALUES (?, ?, 'Discount', 'Reviewer', 'hash', 'ADMIN', CURRENT_TIMESTAMP)
                """, reviewer, reviewer + "@sizz.test");
        var pdf = new org.springframework.mock.web.MockMultipartFile("file", "oficio.pdf", "application/pdf",
                "%PDF-1.4".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        var granted = reservations.authorizeUploadedLetter(reservation.id(), pdf, 25, true, reviewer);
        assertEquals(25, granted.percentage());
        assertNull(granted.reason());
        assertEquals(granted, reservations.getLetterDiscount(reservation.id()).orElseThrow());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM administrative_document WHERE folio = ?",
                Integer.class, granted.letterNumber()));
    }

    @Test
    void onlyOneConcurrentReservationCanConsumeTheLastPlace() throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger created = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var tasks = List.of(
                    pool.submit(() -> tryCreate(ready, start, created, conflicts)),
                    pool.submit(() -> tryCreate(ready, start, created, conflicts)));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            for (var task : tasks) task.get(10, TimeUnit.SECONDS);
        }
        assertEquals(1, created.get());
        assertEquals(1, conflicts.get());
        assertEquals(1, jdbc.queryForObject("SELECT reserved_count FROM time_slot WHERE id = ?", Integer.class, firstSlotId));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM reservation WHERE time_slot_id = ?", Integer.class, firstSlotId));
    }

    @Test
    void reschedulePersistsSlotCapacityAndAuditHistory() {
        var reservation = createOnFirstSlot();

        reservations.reschedule(reservation.id(), new RescheduleReservationRequest(secondSlotId, "Cambio solicitado"), userId);

        assertEquals(secondSlotId, jdbc.queryForObject("SELECT time_slot_id FROM reservation WHERE id = ?", UUID.class, reservation.id()));
        assertEquals(0, jdbc.queryForObject("SELECT reserved_count FROM time_slot WHERE id = ?", Integer.class, firstSlotId));
        assertEquals(1, jdbc.queryForObject("SELECT reserved_count FROM time_slot WHERE id = ?", Integer.class, secondSlotId));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM reservation_history WHERE reservation_id = ? AND action = 'RESCHEDULED'", Integer.class, reservation.id()));
    }

    @Test
    void ownerCannotConfirmButCanCancelOwnPendingReservation() {
        var reservation = createOnFirstSlot();

        assertThrows(AccessDeniedException.class, () -> reservations.updateStatus(reservation.id(),
                new com.zigzag.sizz.reservations.dto.UpdateReservationStatusRequest(
                        com.zigzag.sizz.reservations.model.ReservationStatus.CONFIRMED, null), userId));

        reservations.cancelOwn(reservation.id(), "Cambio de planes", userId);
        assertEquals("CANCELLED", jdbc.queryForObject("SELECT status FROM reservation WHERE id = ?", String.class, reservation.id()));
        assertEquals(0, jdbc.queryForObject("SELECT reserved_count FROM time_slot WHERE id = ?", Integer.class, firstSlotId));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM reservation_history WHERE reservation_id = ? AND action = 'STATUS_CHANGE' AND new_status = 'CANCELLED'", Integer.class, reservation.id()));
    }

    @Test
    void notificationRetryResetsFailedDeliveryToPending() {
        var reservation = createOnFirstSlot();
        jdbc.update("""
                INSERT INTO reservation_notification (id, reservation_id, type, channel, send_status, attempts,
                  recipient, available_at, created_at)
                VALUES (?, ?, 'CONFIRMACION', 'EMAIL', 'FAILED', 1, 'failed@example.test', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, retryNotificationId, reservation.id());

        var retried = notifications.retry(retryNotificationId);

        assertEquals("PENDING", retried.sendStatus());
        assertEquals(1, retried.attempts());
    }

    private void tryCreate(CountDownLatch ready, CountDownLatch start, AtomicInteger created, AtomicInteger conflicts) {
        ready.countDown();
        try {
            if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out waiting to race");
            reservations.createReservation(request(firstSlotId), userId);
            created.incrementAndGet();
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode().value() == 409) conflicts.incrementAndGet();
            else throw exception;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }

    private com.zigzag.sizz.reservations.dto.ReservationResponse createOnFirstSlot() {
        return reservations.createReservation(request(firstSlotId), userId);
    }

    private ReservationRequest request(UUID slotId) {
        return new ReservationRequest(slotId, "Test Owner", userId + "@reservations.test", null, null,
                RequesterType.INDIVIDUAL, 1, null, true, null, formVersionId, Map.of());
    }
}