package com.zigzag.sizz;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import com.zigzag.sizz.catalog.dto.TariffRequest;
import com.zigzag.sizz.catalog.service.TariffService;
import com.zigzag.sizz.integration.k40.K40IntegrationService;
import com.zigzag.sizz.integration.k40.K40Requests;
import com.zigzag.sizz.scholarship.api.ApplicationRequests;
import com.zigzag.sizz.scholarship.service.ScholarshipApplicationService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties = {
        "spring.datasource.url=${SIZZ_TEST_POSTGRES_URL}",
        "spring.datasource.username=${SIZZ_TEST_POSTGRES_USER}",
        "spring.datasource.password=${SIZZ_TEST_POSTGRES_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=validate",
        "sizz.storage.local-path=${java.io.tmpdir}/sizz-review-uploads",
        "security.jwt.secret=test-only-secret-for-sizz-ci-at-least-32-bytes"
})
@EnabledIfEnvironmentVariable(named = "SIZZ_TEST_POSTGRES_URL", matches = ".+")
class ReviewRegressionPostgresTests {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private TariffService tariffs;
    @Autowired private K40IntegrationService k40;
    @Autowired private ScholarshipApplicationService applications;
    @Value("${sizz.storage.local-path}") private Path storageRoot;
    private final UUID activity = UUID.randomUUID(), otherActivity = UUID.randomUUID();
    private UUID visitor, otherVisitor;
    private String priorCapacity;
    private final UUID user = UUID.randomUUID(), period = UUID.randomUUID(), category = UUID.randomUUID();
    private final UUID call = UUID.randomUUID(), grant = UUID.randomUUID(), incident = UUID.randomUUID();
    private final UUID form = UUID.randomUUID(), version = UUID.randomUUID(), application = UUID.randomUUID();
    private final String terminal = "9" + Integer.toUnsignedString(user.hashCode());
    private final LocalDate date = LocalDate.of(2027, 2, 1);
    private final List<String> replacedUploadKeys = new java.util.ArrayList<>();

    @BeforeEach
    void seedIsolatedRecords() {
        jdbc.update("INSERT INTO activity (id, name, duration_minutes) VALUES (?, 'Review', 60), (?, 'Review other', 60)", activity, otherActivity);
        visitor = jdbc.queryForObject("SELECT id FROM visitor_type WHERE code = 'NINO'", UUID.class);
        otherVisitor = jdbc.queryForObject("SELECT id FROM visitor_type WHERE code = 'NINA'", UUID.class);
        priorCapacity = jdbc.queryForObject("SELECT param_value FROM system_parameter WHERE param_key = 'museum_max_capacity'", String.class);
        jdbc.update("UPDATE system_parameter SET param_value = '80' WHERE param_key = 'museum_max_capacity'");
        jdbc.update("INSERT INTO app_user (id, email, first_name, last_name, password_hash, role, created_at, k40_user_id) VALUES (?, ?, 'Review', 'Test', 'hash', 'ADMIN', CURRENT_TIMESTAMP, ?)", user, user + "@sizz.test", terminal);
        jdbc.update("INSERT INTO scholarship_period (id, name, start_date, end_date) VALUES (?, ?, '2027-01-15', '2027-06-30')", period, period.toString());
        jdbc.update("INSERT INTO scholarship_category (id, code, name, monthly_amount, monthly_hours) VALUES (?, ?, 'Review', 100, 60)", category, category.toString());
        jdbc.update("INSERT INTO scholarship_call (id, period_id, name, opens_on, closes_on, duration_months, total_budget, status) VALUES (?, ?, 'Review', CURRENT_DATE - 1, CURRENT_DATE + 1, 3, 1000, 'OPEN')", call, period);
        jdbc.update("""
                INSERT INTO scholarship_grant (id, call_id, student_id, period_id, category_id, granted_by,
                  category_code_snapshot, category_name_snapshot, monthly_amount_snapshot, monthly_hours_snapshot,
                  duration_months, committed_amount, awarded_at)
                VALUES (?, ?, ?, ?, ?, ?, 'Review', 'Review', 100, 60, 3, 300, CURRENT_TIMESTAMP)
                """, grant, call, user, period, category, user);
        jdbc.update("INSERT INTO guide_attendance (id, grant_id, work_date, punch_count, first_punch, last_punch, status) VALUES (?, ?, ?, 1, '2027-02-01 09:00', '2027-02-01 09:00', 'INCIDENT')", incident, grant, date);
    }

    @AfterEach
    void deleteOnlyTestRecords() throws Exception {
        var keys = new java.util.ArrayList<>(replacedUploadKeys);
        keys.addAll(jdbc.queryForList("SELECT storage_key FROM scholarship_application_file WHERE application_id = ?", String.class, application));
        for (var key : keys) {
            var path = storageRoot.toAbsolutePath().normalize().resolve(key).normalize();
            assertTrue(path.startsWith(storageRoot.toAbsolutePath().normalize()));
            Files.deleteIfExists(path);
        }
        jdbc.update("DELETE FROM scholarship_application WHERE id = ?", application);
        jdbc.update("DELETE FROM scholarship_form WHERE id = ?", form);
        jdbc.update("DELETE FROM guide_attendance WHERE grant_id = ?", grant);
        jdbc.update("DELETE FROM scholarship_monthly_hours WHERE grant_id = ?", grant);
        jdbc.update("DELETE FROM scholarship_grant WHERE id = ?", grant);
        jdbc.update("DELETE FROM scholarship_call WHERE id = ?", call);
        jdbc.update("DELETE FROM scholarship_category WHERE id = ?", category);
        jdbc.update("DELETE FROM scholarship_period WHERE id = ?", period);
        jdbc.update("DELETE FROM app_user WHERE id = ?", user);
        jdbc.update("DELETE FROM tariff WHERE description = ?", user.toString());
        jdbc.update("DELETE FROM activity WHERE id IN (?, ?)", activity, otherActivity);
        jdbc.update("UPDATE system_parameter SET param_value = ? WHERE param_key = 'museum_max_capacity'", priorCapacity);
    }

    @Test
    void tariffPutActuallyPersistsBothAssociations() {
        var original = tariffs.createTariff(request(otherVisitor));
        tariffs.updateTariff(original.id(), request(visitor));
        assertNull(jdbc.queryForObject("SELECT activity_id FROM tariff WHERE id = ?", UUID.class, original.id()));
        assertEquals(visitor, jdbc.queryForObject("SELECT visitor_type_id FROM tariff WHERE id = ?", UUID.class, original.id()));
    }

    @Test
    void seasonalAndActivitySpecificCreationAreRejected() {
        assertThrows(ResponseStatusException.class, () -> tariffs.createTariff(new TariffRequest(
                null, visitor, 120, date, date.plusDays(7), true, "Festival", "GEN", null, 50, 4, date, date, true)));
        assertThrows(ResponseStatusException.class, () -> tariffs.createTariff(new TariffRequest(
                activity, visitor, 120, date, date.plusDays(7))));
    }

    @Test
    void overlappingCreatesCannotBothCommit() throws Exception {
        var error = race(() -> tariffs.createTariff(request(visitor)), () -> tariffs.createTariff(request(visitor)));
        assertEquals(HttpStatus.CONFLICT, assertInstanceOf(ResponseStatusException.class, error).getStatusCode());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM tariff WHERE description = ? AND visitor_type_id = ?", Integer.class, user.toString(), visitor));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void overlappingCreateAndMoveCannotBothCommit(boolean createFirst) throws Exception {
        var original = tariffs.createTariff(request(otherVisitor));
        Runnable create = () -> tariffs.createTariff(request(visitor));
        Runnable move = () -> tariffs.updateTariff(original.id(), request(visitor));
        var error = race(createFirst ? create : move, createFirst ? move : create);
        assertEquals(HttpStatus.CONFLICT, assertInstanceOf(ResponseStatusException.class, error).getStatusCode());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM tariff WHERE description = ? AND visitor_type_id = ?", Integer.class, user.toString(), visitor));
    }

    @Test
    void onlyOneConcurrentIncidentResolutionCanCommit() throws Exception {
        var error = race(() -> k40.resolve(incident, LocalTime.NOON, "First decision", user),
                () -> k40.resolve(incident, LocalTime.of(17, 0), "Second decision", user));
        assertEquals(HttpStatus.BAD_REQUEST, assertInstanceOf(ResponseStatusException.class, error).getStatusCode());
        assertEquals("First decision", jdbc.queryForObject("SELECT explanation FROM guide_attendance WHERE id = ?", String.class, incident));
        assertEquals(180L, jdbc.queryForObject("SELECT worked_minutes FROM guide_attendance WHERE id = ?", Long.class, incident));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void connectorUpdatesAndResolutionPreserveTheAdministrativeDecision(boolean resolveFirst) throws Exception {
        Runnable resolve = () -> k40.resolve(incident, LocalTime.NOON, "Decision", user);
        Runnable daily = () -> k40.recordDaily(new K40Requests.DailyPunches(terminal, date, List.of(LocalTime.of(9, 0), LocalTime.of(17, 0))));
        assertNull(race(resolveFirst ? resolve : daily, resolveFirst ? daily : resolve));
        assertEquals("RESOLVED_WITH_HOURS", jdbc.queryForObject("SELECT status FROM guide_attendance WHERE id = ?", String.class, incident));
        assertEquals(180L, jdbc.queryForObject("SELECT worked_minutes FROM guide_attendance WHERE id = ?", Long.class, incident));
    }

    @Test
    void replacingPersistedAnswersAndFilesKeepsOneRowPerField() {
        jdbc.update("INSERT INTO scholarship_form (id, name, purpose, created_by, created_at) VALUES (?, 'Review', 'APPLICATION', ?, CURRENT_TIMESTAMP)", form, user);
        jdbc.update("INSERT INTO scholarship_form_version (id, form_id, version_number, created_at) VALUES (?, ?, 1, CURRENT_TIMESTAMP)", version, form);
        jdbc.update("INSERT INTO scholarship_form_field (id, version_id, field_key, label, type, required, sort_order) VALUES (?, ?, 'name', 'Name', 'SHORT_TEXT', TRUE, 0), (?, ?, 'proof', 'Proof', 'FILE', TRUE, 1)", UUID.randomUUID(), version, UUID.randomUUID(), version);
        jdbc.update("INSERT INTO scholarship_form_field_file_type (field_id, sort_order, file_type) SELECT id, 0, 'PDF' FROM scholarship_form_field WHERE version_id = ? AND field_key = 'proof'", version);
        jdbc.update("INSERT INTO scholarship_application (id, student_id, call_id, period_id, application_type, form_version_id, status, created_at) VALUES (?, ?, ?, ?, 'NEW_ENTRY', ?, 'DRAFT', CURRENT_TIMESTAMP)", application, user, call, period, version);
        applications.saveAnswers(application, new ApplicationRequests.Answers(Map.of("name", "First")), user);
        applications.saveAnswers(application, new ApplicationRequests.Answers(Map.of("name", "Second")), user);
        var pdf = new MockMultipartFile("file", "proof.pdf", "application/pdf", "%PDF-1.7\nbody".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var first = applications.upload(application, "proof", pdf, user);
        replacedUploadKeys.add(jdbc.queryForObject("SELECT storage_key FROM scholarship_application_file WHERE id = ?", String.class, first.id()));
        applications.upload(application, "proof", pdf, user);
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM scholarship_application_answer WHERE application_id = ?", Integer.class, application));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM scholarship_application_file WHERE application_id = ?", Integer.class, application));
        assertEquals("Second", applications.getMine(application, user).answers().get("name"));
    }

    private TariffRequest request(UUID visitorId) {
        return new TariffRequest(null, visitorId, 1000, date, date, false, null, null, user.toString(), null, null, null, null, false);
    }

    private Throwable race(Runnable firstOperation, Runnable secondOperation) throws Exception {
        var tx = new TransactionTemplate(transactionManager);
        tx.setTimeout(20);
        var holding = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var started = new CountDownLatch(1);
        var pid = new AtomicInteger();
        try (var executor = Executors.newFixedThreadPool(2)) {
            try {
                var first = executor.submit(() -> {
                    try {
                        tx.executeWithoutResult(status -> { firstOperation.run(); holding.countDown(); await(release); });
                    } finally { holding.countDown(); }
                });
                await(holding);
                if (first.isDone()) first.get();
                var second = executor.submit(() -> tx.executeWithoutResult(status -> {
                    pid.set(jdbc.queryForObject("SELECT pg_backend_pid()", Integer.class));
                    started.countDown();
                    secondOperation.run();
                }));
                await(started);
                boolean blocked = false;
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                while (System.nanoTime() < deadline && !second.isDone()) {
                    blocked = Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM pg_stat_activity WHERE pid = ? AND wait_event_type = 'Lock')", Boolean.class, pid.get()));
                    if (blocked) break;
                    Thread.sleep(10);
                }
                assertTrue(blocked, "The competing transaction must wait for the same database lock");
                release.countDown();
                first.get(10, TimeUnit.SECONDS);
                try { second.get(10, TimeUnit.SECONDS); return null; }
                catch (ExecutionException exception) { return exception.getCause(); }
            } finally {
                release.countDown();
                executor.shutdown();
                assertTrue(executor.awaitTermination(20, TimeUnit.SECONDS));
            }
        }
    }

    private static void await(CountDownLatch latch) {
        try { assertTrue(latch.await(10, TimeUnit.SECONDS), "Timed out waiting for the other transaction"); }
        catch (InterruptedException exception) { Thread.currentThread().interrupt(); throw new AssertionError(exception); }
    }
}
