package com.zigzag.sizz;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import com.zigzag.sizz.scholarship.api.TrainingRequests;
import com.zigzag.sizz.scholarship.service.ScholarshipTrainingService;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties = {
        "spring.datasource.url=${SIZZ_TEST_POSTGRES_URL}",
        "spring.datasource.username=${SIZZ_TEST_POSTGRES_USER}",
        "spring.datasource.password=${SIZZ_TEST_POSTGRES_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=validate",
        "security.jwt.secret=test-only-secret-for-sizz-ci-at-least-32-bytes"
})
@EnabledIfEnvironmentVariable(named = "SIZZ_TEST_POSTGRES_URL", matches = ".+")
class ScholarshipTrainingConcurrencyTests {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private ScholarshipTrainingService training;

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void attendanceAndWeightChangeCannotBothCommit(boolean attendanceFirst) throws Exception {
        var periodId = UUID.randomUUID();
        var callId = UUID.randomUUID();
        var sessionId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var tx = new TransactionTemplate(transactionManager);
        tx.setTimeout(15);
        tx.executeWithoutResult(status -> {
            jdbc.update("INSERT INTO scholarship_period (id, name, start_date, end_date) VALUES (?, ?, CURRENT_DATE, CURRENT_DATE + 30)", periodId, "Race " + periodId);
            jdbc.update("""
                    INSERT INTO scholarship_call (id, period_id, name, opens_on, closes_on, duration_months, total_budget, status)
                    VALUES (?, ?, 'Race', CURRENT_DATE, CURRENT_DATE + 30, 1, 1000, 'OPEN')
                    """, callId, periodId);
            jdbc.update("INSERT INTO scholarship_training_session (id, call_id, name, weight) VALUES (?, ?, 'Race', 100)", sessionId, callId);
            jdbc.update("""
                    INSERT INTO app_user (id, email, first_name, last_name, password_hash, role, created_at)
                    VALUES (?, ?, 'Race', 'Test', 'hash', 'ADMIN', CURRENT_TIMESTAMP)
                    """, userId, userId + "@sizz.test");
        });
        var holding = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var started = new CountDownLatch(1);
        var waiterPid = new AtomicInteger();
        Runnable present = () -> training.present(sessionId, userId, userId);
        Runnable edit = () -> training.update(sessionId, new TrainingRequests.Session("Race", BigDecimal.valueOf(80)));

        try (var executor = Executors.newFixedThreadPool(2)) {
            try {
                var first = executor.submit(() -> {
                    try {
                        tx.executeWithoutResult(status -> {
                            (attendanceFirst ? present : edit).run();
                            holding.countDown();
                            await(release);
                        });
                    } finally {
                        holding.countDown();
                    }
                });
                await(holding);
                if (first.isDone()) first.get();
                var second = executor.submit(() -> tx.executeWithoutResult(status -> {
                    waiterPid.set(jdbc.queryForObject("SELECT pg_backend_pid()", Integer.class));
                    started.countDown();
                    (attendanceFirst ? edit : present).run();
                }));
                await(started);
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                boolean blocked = false;
                while (System.nanoTime() < deadline && !second.isDone()) {
                    blocked = Boolean.TRUE.equals(jdbc.queryForObject(
                            "SELECT EXISTS (SELECT 1 FROM pg_stat_activity WHERE pid = ? AND wait_event_type = 'Lock')",
                            Boolean.class, waiterPid.get()));
                    if (blocked) break;
                    Thread.sleep(10);
                }
                assertTrue(blocked, "The competing operation must wait for the same PostgreSQL row lock");
                release.countDown();
                first.get(10, TimeUnit.SECONDS);
                var error = assertThrows(ExecutionException.class, () -> second.get(10, TimeUnit.SECONDS));
                assertEquals(HttpStatus.BAD_REQUEST, assertInstanceOf(ResponseStatusException.class, error.getCause()).getStatusCode());
                assertEquals(attendanceFirst ? 1 : 0, jdbc.queryForObject(
                        "SELECT count(*) FROM scholarship_training_attendance WHERE session_id = ?", Integer.class, sessionId));
                assertEquals(0, jdbc.queryForObject("SELECT weight FROM scholarship_training_session WHERE id = ?",
                        BigDecimal.class, sessionId).compareTo(BigDecimal.valueOf(attendanceFirst ? 100 : 80)));
            } finally {
                release.countDown();
                executor.shutdown();
                assertTrue(executor.awaitTermination(20, TimeUnit.SECONDS));
            }
        } finally {
            tx.executeWithoutResult(status -> {
                jdbc.update("DELETE FROM scholarship_call WHERE id = ?", callId);
                jdbc.update("DELETE FROM scholarship_period WHERE id = ?", periodId);
                jdbc.update("DELETE FROM app_user WHERE id = ?", userId);
            });
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(10, TimeUnit.SECONDS), "Timed out waiting for the competing transaction");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError(exception);
        }
    }
}
