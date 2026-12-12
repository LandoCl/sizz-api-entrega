package com.zigzag.sizz.reports.service;

import com.zigzag.sizz.reports.dto.WeeklyReportPoint;
import com.zigzag.sizz.reports.dto.WeeklyReportPoint.VisitorCount;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

@Service
public class WeeklyReportService {
    private static final ZoneId MUSEUM_ZONE = ZoneId.of("America/Mexico_City");
    private static final String ATTENDED_VISITS = """
            FROM reservation r JOIN time_slot t ON t.id = r.time_slot_id
            WHERE r.status = 'ATTENDED' AND t.slot_date >= :start AND t.slot_date < :end
            """;
    private static final String RECEIVED_REQUESTS = """
            FROM reservation r WHERE r.created_at >= :start AND r.created_at < :end
            """;

    private final JdbcClient jdbc;

    public WeeklyReportService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<WeeklyReportPoint> get(String report, int weeks) {
        LocalDate today = LocalDate.now(MUSEUM_ZONE);
        LocalDate firstWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .minusWeeks(weeks - 1L);
        List<WeeklyReportPoint> points = new ArrayList<>(weeks);
        for (int index = 0; index < weeks; index++) {
            LocalDate start = firstWeek.plusWeeks(index);
            LocalDate endExclusive = index == weeks - 1 ? today.plusDays(1) : start.plusWeeks(1);
            points.add(switch (report) {
                case "afluencia" -> reservationPoint(start, endExclusive, true);
                case "reservaciones" -> reservationPoint(start, endExclusive, false);
                case "taquilla" -> salesPoint(start, endExclusive);
                default -> throw new IllegalArgumentException("El tipo de reporte no es válido.");
            });
        }
        return points;
    }

    private WeeklyReportPoint reservationPoint(LocalDate start, LocalDate endExclusive, boolean attendance) {
        String scope = attendance ? ATTENDED_VISITS : RECEIVED_REQUESTS;
        Object startParam = attendance ? start : startOfDay(start);
        Object endParam = attendance ? endExclusive : startOfDay(endExclusive);
        var totals = jdbc.sql("""
                SELECT COUNT(*) AS requests,
                       COALESCE(SUM(CASE WHEN r.status <> 'CANCELLED' THEN r.visitor_count ELSE 0 END), 0)
                           AS visitors
                """ + scope)
                .param("start", startParam).param("end", endParam)
                .query((row, index) -> new ReservationTotals(row.getLong("requests"), row.getLong("visitors")))
                .single();
        var counts = new ArrayList<>(visitorCounts("""
                SELECT v.code, v.name, SUM(d.quantity) AS quantity
                FROM reservation_detail d JOIN visitor_type v ON v.id = d.visitor_type_id
                JOIN (
                    SELECT r.id
                """ + scope + """
                    AND r.status <> 'CANCELLED'
                ) matching ON matching.id = d.reservation_id
                GROUP BY v.code, v.name
                ORDER BY v.name
                """, startParam, endParam));
        long unclassified = totals.visitors() - counts.stream().mapToLong(VisitorCount::count).sum();
        if (unclassified > 0) counts.add(new VisitorCount(null, "Sin desglose", unclassified));
        long value = attendance ? totals.visitors() : totals.requests();
        return new WeeklyReportPoint(start, endExclusive.minusDays(1), value, counts);
    }

    private WeeklyReportPoint salesPoint(LocalDate start, LocalDate endExclusive) {
        var counts = visitorCounts("""
                SELECT v.code, COALESCE(v.name, 'Sin desglose') AS name, SUM(i.quantity) AS quantity
                FROM sale_item i JOIN sale s ON s.id = i.sale_id
                LEFT JOIN visitor_type v ON v.id = i.visitor_type_id
                WHERE s.status = 'COMPLETED' AND s.created_at >= :start AND s.created_at < :end
                GROUP BY v.code, v.name
                ORDER BY name
                """, startOfDay(start), startOfDay(endExclusive));
        return new WeeklyReportPoint(start, endExclusive.minusDays(1),
                counts.stream().mapToLong(VisitorCount::count).sum(), counts);
    }

    private List<VisitorCount> visitorCounts(String sql, Object start, Object endExclusive) {
        return jdbc.sql(sql).param("start", start).param("end", endExclusive)
                .query((row, index) -> new VisitorCount(row.getString("code"), row.getString("name"), row.getLong("quantity")))
                .list();
    }

    private static OffsetDateTime startOfDay(LocalDate date) {
        return date.atStartOfDay(MUSEUM_ZONE).toOffsetDateTime();
    }

    private record ReservationTotals(long requests, long visitors) {}
}
