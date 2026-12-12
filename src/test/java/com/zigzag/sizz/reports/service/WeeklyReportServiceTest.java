package com.zigzag.sizz.reports.service;

import com.zigzag.sizz.reports.dto.WeeklyReportPoint;
import com.zigzag.sizz.reports.dto.WeeklyReportPoint.VisitorCount;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

import static org.assertj.core.api.Assertions.assertThat;

class WeeklyReportServiceTest {
    @Test
    void aggregatesOperationalDataInMuseumWeeksAndExcludesCancelledSales() {
        var database = new EmbeddedDatabaseBuilder().generateUniqueName(true).setType(EmbeddedDatabaseType.H2).build();
        try {
            var jdbc = JdbcClient.create(database);
            jdbc.sql("CREATE TABLE time_slot (id INTEGER PRIMARY KEY, slot_date DATE)").update();
            jdbc.sql("""
                    CREATE TABLE reservation (id INTEGER PRIMARY KEY, time_slot_id INTEGER, status VARCHAR(20), visitor_count INTEGER,
                    created_at TIMESTAMP WITH TIME ZONE)
                    """).update();
            jdbc.sql("CREATE TABLE sale (id INTEGER PRIMARY KEY, status VARCHAR(20), created_at TIMESTAMP WITH TIME ZONE)").update();
            jdbc.sql("CREATE TABLE sale_item (sale_id INTEGER, visitor_type_id INTEGER, quantity INTEGER)").update();
            jdbc.sql("CREATE TABLE visitor_type (id INTEGER PRIMARY KEY, code VARCHAR(32), name VARCHAR(80))").update();
            jdbc.sql("CREATE TABLE reservation_detail (reservation_id INTEGER, visitor_type_id INTEGER, quantity INTEGER)").update();
            jdbc.sql("INSERT INTO visitor_type VALUES (1, 'NINO', 'Niño'), (2, 'ADULTO', 'Adulto')").update();
            ZoneId zone = ZoneId.of("America/Mexico_City");
            LocalDate monday = LocalDate.now(zone).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            var currentWeek = monday.atStartOfDay(zone).toOffsetDateTime();
            var previousWeek = currentWeek.minusSeconds(1);
            jdbc.sql("INSERT INTO time_slot VALUES (1, :visitDate)").param("visitDate", monday).update();
            jdbc.sql("INSERT INTO reservation VALUES (1, 1, 'ATTENDED', 25, :created), (2, 1, 'PENDING', 10, :created), (3, 1, 'CANCELLED', 100, :created)")
                    .param("created", previousWeek).update();
            jdbc.sql("INSERT INTO sale VALUES (1, 'COMPLETED', :created), (2, 'CANCELLED', :created)")
                    .param("created", currentWeek).update();
            jdbc.sql("INSERT INTO sale_item VALUES (1, 1, 3), (1, NULL, 2), (2, 2, 99)").update();
            jdbc.sql("INSERT INTO reservation_detail VALUES (1, 1, 20), (1, 2, 5), (2, 1, 7), (3, 2, 100)").update();

            var reports = new WeeklyReportService(jdbc);
            assertThat(reports.get("afluencia", 4)).extracting(WeeklyReportPoint::value).containsExactly(0L, 0L, 0L, 25L);
            assertThat(reports.get("reservaciones", 4)).extracting(WeeklyReportPoint::value).containsExactly(0L, 0L, 3L, 0L);
            assertThat(reports.get("taquilla", 4)).extracting(WeeklyReportPoint::value).containsExactly(0L, 0L, 0L, 5L);
            assertThat(reports.get("taquilla", 4).getLast().startDate()).isEqualTo(monday);
            assertThat(reports.get("afluencia", 4).getLast().visitors()).containsExactlyInAnyOrder(
                    new VisitorCount("NINO", "Niño", 20), new VisitorCount("ADULTO", "Adulto", 5));
            assertThat(reports.get("reservaciones", 4).get(2).visitors()).containsExactlyInAnyOrder(
                    new VisitorCount("NINO", "Niño", 27), new VisitorCount("ADULTO", "Adulto", 5),
                    new VisitorCount(null, "Sin desglose", 3));
            assertThat(reports.get("taquilla", 4).getLast().visitors()).containsExactlyInAnyOrder(
                    new VisitorCount("NINO", "Niño", 3), new VisitorCount(null, "Sin desglose", 2));
        } finally {
            database.shutdown();
        }
    }
}
