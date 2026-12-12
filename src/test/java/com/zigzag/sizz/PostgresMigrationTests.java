package com.zigzag.sizz;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import com.zigzag.sizz.admin.dto.UpdateParameterRequest;
import com.zigzag.sizz.catalog.dto.TariffRequest;
import com.zigzag.sizz.catalog.service.TariffService;
import com.zigzag.sizz.reservations.dto.ScheduleTemplateRequest;
import com.zigzag.sizz.reservations.dto.TimeSlotExceptionRequest;
import com.zigzag.sizz.reservations.dto.TimeSlotUpdateRequest;
import com.zigzag.sizz.ticketboot.dto.SaleItemRequest;
import com.zigzag.sizz.ticketboot.dto.SaleRequest;
import com.zigzag.sizz.ticketboot.service.GuideAccessService;
import com.zigzag.sizz.ticketboot.service.SaleService;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.datasource.url=${SIZZ_TEST_POSTGRES_URL}",
        "spring.datasource.username=${SIZZ_TEST_POSTGRES_USER}",
        "spring.datasource.password=${SIZZ_TEST_POSTGRES_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=validate",
        "security.jwt.secret=test-only-secret-for-sizz-ci-at-least-32-bytes"
})
@EnabledIfEnvironmentVariable(named = "SIZZ_TEST_POSTGRES_URL", matches = ".+")
class PostgresMigrationTests {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private GuideAccessService guideAccess;
    @Autowired private SaleService sales;
    @Autowired private TariffService tariffs;

    @Autowired private com.zigzag.sizz.portal.service.PortalContentService content;
    @Autowired private com.zigzag.sizz.reservations.service.ScheduleTemplateService schedules;
    @Autowired private com.zigzag.sizz.reservations.service.TimeSlotService slots;
    @Autowired private com.zigzag.sizz.admin.service.SystemParameterService parameters;

    @Autowired private com.zigzag.sizz.catalog.service.ActivityService activities;
    @Autowired private com.zigzag.sizz.portal.service.PublicService portal;
    @Autowired private jakarta.persistence.EntityManager entities;

    @Test
    @Transactional
    void reorderedExperiencesAppearInTheSameOrderInAdministrationAndThePortal() {
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO activity (id, name, duration_minutes, active, status, show_in_catalog, catalog_order)
                VALUES (?, 'Primera', 30, true, 'PUBLISHED', true, 1),
                       (?, 'Segunda', 30, true, 'PUBLISHED', true, 2)
                """, first, second);
        var expected = java.util.List.of(second, first);
        activities.reorderActivities(expected);
        entities.flush();
        entities.clear();

        assertEquals(expected, activities.getAllActivities().stream().map(activity -> activity.id()).toList());
        assertEquals(expected, portal.getPublicActivities().stream().map(activity -> activity.id()).toList());
    }

    @Test
    @Transactional
    void publishesQuestionsForAllFourTopics() {
        var help = content.get("ayuda");
        assertEquals(15, help.questions().size());
        assertEquals(4, help.questions().stream().map(q -> q.topic()).distinct().count());
        var edited = new com.zigzag.sizz.portal.dto.PortalSectionContent.Question(1, 0, "Pregunta editada", "Respuesta editada");
        content.update("ayuda", new com.zigzag.sizz.portal.dto.PortalSectionContent(
                help.title(), help.description(), java.util.List.of(edited)));
        assertTrue(content.get("ayuda").questions().contains(edited));
    }

    @Test
    @Transactional
    void regularSlotsFollowMuseumCapacityAndOnlyExtraordinarySlotsKeepCustomCapacity() {
        var date = LocalDate.now().plusWeeks(8);
        var start = LocalTime.of(9, 0);
        parameters.update("museum_max_capacity", new UpdateParameterRequest("80"), null);
        var template = schedules.createTemplate(new ScheduleTemplateRequest(null, date.getDayOfWeek().getValue(),
                start, start.plusHours(1), null, true));
        assertNull(template.activityId());
        assertEquals(80, template.maxCapacity());
        var generated = slots.generateSlots(template.id(), date, date.plusWeeks(1));
        assertEquals(2, generated.size());
        assertTrue(generated.stream().allMatch(slot -> slot.activityId() == null && slot.maxCapacity() == 80));
        var first = generated.getFirst().slotId();
        var moved = slots.updateSlot(first, new TimeSlotUpdateRequest(start.minusHours(1), start, null, null), null);
        assertEquals(80, moved.maxCapacity());

        var extraordinary = slots.createException(new TimeSlotExceptionRequest(null, date, start, start.plusHours(1), 50), null);
        var extraordinaryAtLimit = slots.createException(new TimeSlotExceptionRequest(null, date, start.plusHours(1),
                start.plusHours(2), 80), null);
        entities.flush();
        jdbc.update("UPDATE time_slot SET max_capacity = 60, capacity_override = 60 WHERE id = ?", first);
        parameters.update("museum_max_capacity", new UpdateParameterRequest("120"), null);

        assertEquals(120, jdbc.queryForObject("SELECT max_capacity FROM time_slot WHERE id = ?", Integer.class, first));
        assertNull(jdbc.queryForObject("SELECT capacity_override FROM time_slot WHERE id = ?", Integer.class, first));
        assertEquals(120, jdbc.queryForObject("SELECT max_capacity FROM time_slot WHERE id = ?", Integer.class, generated.getLast().slotId()));
        assertEquals(50, jdbc.queryForObject("SELECT max_capacity FROM time_slot WHERE id = ?", Integer.class, extraordinary.slotId()));
        assertEquals(80, jdbc.queryForObject("SELECT max_capacity FROM time_slot WHERE id = ?", Integer.class, extraordinaryAtLimit.slotId()));
        assertThrows(ResponseStatusException.class, () -> slots.createException(
                new TimeSlotExceptionRequest(null, date, start.plusHours(2), start.plusHours(3), 121), null));
    }

    @Test
    @Transactional
    void guideReadsOnlyTheMuseumParameterAndItsCurrentOccupancyConstrainsReductions() {
        jdbc.update("INSERT INTO system_parameter (param_key, param_value, description) VALUES ('guide_max_capacity', '300', '')");
        assertNull(guideAccess.capacity().capacity());

        parameters.update("museum_max_capacity", new UpdateParameterRequest("80"), null);
        var today = LocalDate.now(ZoneId.of("America/Mexico_City"));
        jdbc.update("INSERT INTO guide_ticket_access (folio, visit_date, visitors) VALUES ('TEST-OCCUPANCY', ?, 70)", today);
        assertEquals(80, guideAccess.capacity().capacity());
        assertEquals(70, guideAccess.capacity().current());
        assertTrue(parameters.getAll().stream().noneMatch(parameter -> parameter.paramKey().equals("guide_max_capacity")));
        var error = assertThrows(IllegalArgumentException.class,
                () -> parameters.update("museum_max_capacity", new UpdateParameterRequest("69"), null));
        assertTrue(error.getMessage().contains("personas que están dentro"));
    }

    @Test
    @Transactional
    void admissionsAndBoxOfficeUseTheCurrentMuseumLimit() {
        var today = LocalDate.now(ZoneId.of("America/Mexico_City"));
        var cashier = jdbc.queryForObject("""
                INSERT INTO app_user (email, password_hash, first_name, last_name, role, created_at)
                VALUES ('capacity-cashier@sizz.test', 'hash', 'Cashier', 'Test', 'CONTROL', CURRENT_TIMESTAMP)
                RETURNING id
                """, UUID.class);
        jdbc.update("""
                INSERT INTO shift (cashier_id, opened_at, opening_amount, status, created_at)
                VALUES (?, CURRENT_TIMESTAMP, 0, 'OPEN', CURRENT_TIMESTAMP)
                """, cashier);
        var visitor = jdbc.queryForObject("SELECT id FROM visitor_type WHERE code = 'ADULTO'", UUID.class);
        parameters.update("museum_max_capacity", new UpdateParameterRequest("3"), null);
        var tariff = tariffs.createTariff(new TariffRequest(null, visitor, 100, today, null));
        var child = jdbc.queryForObject("SELECT id FROM visitor_type WHERE code = 'NINO'", UUID.class);
        var childTariff = tariffs.createTariff(new TariffRequest(null, child, 100, today, null));
        var order = new SaleRequest(cashier, null, null, today, "CASH", 200, 0,
                List.of(new SaleItemRequest(tariff.id(), 2)));
        var first = sales.createSale(order, cashier, false);
        var second = sales.createSale(order, cashier, false);

        assertEquals(2, guideAccess.scan(first.folio(), 2).capacity().current());
        var denied = assertThrows(ResponseStatusException.class, () -> guideAccess.scan(second.folio(), 2));
        assertTrue(denied.getReason().contains("3 personas"));
        assertEquals("EXIT", guideAccess.scan(first.folio(), 2).action());
        assertEquals(2, guideAccess.scan(second.folio(), 2).capacity().current());
        var aboveLimit = new SaleRequest(cashier, null, null, today, "CASH", 400, 0,
                List.of(new SaleItemRequest(tariff.id(), 2), new SaleItemRequest(childTariff.id(), 2)));
        var rejectedSale = assertThrows(ResponseStatusException.class, () -> sales.createSale(aboveLimit, cashier, false));
        assertTrue(rejectedSale.getReason().contains("máximo de boletos"));

        jdbc.update("UPDATE system_parameter SET param_value = '' WHERE param_key = 'museum_max_capacity'");
        var unconfigured = assertThrows(ResponseStatusException.class, () -> sales.createSale(order, cashier, false));
        assertTrue(unconfigured.getReason().contains("Configuración"));
    }

    @Test
    void migrationsApplyAndMatchTheJpaEntities() {
        assertEquals(0, jdbc.queryForObject(
                "SELECT count(*) FROM system_parameter WHERE param_key = 'email_remitente'", Integer.class));
    }

    @Test
    void databaseGeneratorUsesV7TimestampVariantAndDistinctRandomValues() {
        long before = System.currentTimeMillis();
        var ids = jdbc.query("SELECT sizz_uuid_v7() FROM generate_series(1, 1000)",
                (rs, row) -> rs.getObject(1, UUID.class));
        long after = System.currentTimeMillis();

        assertEquals(1000, ids.stream().distinct().count());
        for (var id : ids) {
            assertEquals(7, id.version());
            assertEquals(2, id.variant());
            long timestamp = id.getMostSignificantBits() >>> 16;
            assertTrue(timestamp >= before && timestamp <= after);
        }
        assertEquals(0, jdbc.queryForObject("""
                SELECT count(*) FROM information_schema.columns
                WHERE table_schema = 'public' AND column_name = 'id' AND data_type = 'uuid'
                  AND (column_default IS NULL OR column_default NOT LIKE '%sizz_uuid_v7()%')
                """, Integer.class));
    }

    @Test
    @Transactional
    void sqlInsertWithoutIdUsesV7AndExplicitLegacyV4IsPreserved() {
        var generated = jdbc.queryForObject("""
                INSERT INTO app_user (email, password_hash, first_name, last_name, role, created_at)
                VALUES ('uuid-default@sizz.test', 'hash', 'UUID', 'Default', 'USER', CURRENT_TIMESTAMP)
                RETURNING id
                """, UUID.class);
        assertEquals(7, generated.version());

        var legacy = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO app_user (id, email, password_hash, first_name, last_name, role, created_at)
                VALUES (?, 'uuid-legacy@sizz.test', 'hash', 'UUID', 'Legacy', 'USER', CURRENT_TIMESTAMP)
                """, legacy);
        assertEquals(legacy, jdbc.queryForObject("SELECT id FROM app_user WHERE email = 'uuid-legacy@sizz.test'", UUID.class));
    }
}
