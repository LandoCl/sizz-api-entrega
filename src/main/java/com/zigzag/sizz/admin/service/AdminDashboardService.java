package com.zigzag.sizz.admin.service;

import com.zigzag.sizz.admin.dto.AdminDashboardResponse;
import com.zigzag.sizz.admin.dto.AdminDashboardResponse.DayTraffic;
import com.zigzag.sizz.admin.dto.AdminDashboardResponse.RecentActivity;
import com.zigzag.sizz.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AdminDashboardService {
    private static final ZoneId ZONE = ZoneId.of("America/Mexico_City");

    private final EntityManager entityManager;
    private final UserRepository userRepository;

    public AdminDashboardService(EntityManager entityManager, UserRepository userRepository) {
        this.entityManager = entityManager;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse get(UUID userId) {
        LocalDate today = LocalDate.now(ZONE);
        LocalDate monday = today.with(DayOfWeek.MONDAY);
        LocalDate yesterday = today.minusDays(1);
        // El lunes, "ayer" cae en la semana anterior
        LocalDate from = yesterday.isBefore(monday) ? yesterday : monday;
        LocalDate to = monday.plusDays(6);

        String firstName = userRepository.findById(userId).map(u -> u.getFirstName()).orElse("");

        Object[] experiences = (Object[]) entityManager.createNativeQuery("""
                select count(*) filter (where status = 'PUBLISHED' and active),
                       count(*) filter (where status = 'PUBLISHED' and active and created_at >= :monthStart)
                from activity
                """)
                .setParameter("monthStart", today.withDayOfMonth(1).atStartOfDay(ZONE).toOffsetDateTime())
                .getSingleResult();

        Map<LocalDate, long[]> traffic = traffic(from, to);

        Object[] reservations = (Object[]) entityManager.createNativeQuery("""
                select count(*) filter (where r.status in ('CONFIRMED', 'ATTENDED')),
                       count(*) filter (where r.status = 'CONFIRMED')
                from reservation r
                join time_slot t on t.id = r.time_slot_id
                where t.slot_date = :today
                """)
                .setParameter("today", today)
                .getSingleResult();

        List<DayTraffic> week = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate day = monday.plusDays(i);
            long[] counts = traffic.getOrDefault(day, new long[2]);
            week.add(new DayTraffic(day, counts[0], counts[1]));
        }

        return new AdminDashboardResponse(
                firstName,
                number(experiences[0]),
                number(experiences[1]),
                total(traffic, today),
                total(traffic, yesterday),
                number(reservations[0]),
                number(reservations[1]),
                week,
                recentActivity());
    }

    // Visitantes por día: boletos vendidos para esa fecha y grupos confirmados o atendidos
    private Map<LocalDate, long[]> traffic(LocalDate from, LocalDate to) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                select to_char(day, 'YYYY-MM-DD'), sum(general), sum(school)
                from (
                    select s.visit_date as day, i.quantity as general, 0 as school
                    from sale s
                    join sale_item i on i.sale_id = s.id
                    where s.status = 'COMPLETED' and s.visit_date between :from and :to
                    union all
                    select t.slot_date,
                           case when r.requester_type = 'SCHOOL' then 0 else r.visitor_count end,
                           case when r.requester_type = 'SCHOOL' then r.visitor_count else 0 end
                    from reservation r
                    join time_slot t on t.id = r.time_slot_id
                    where r.status in ('CONFIRMED', 'ATTENDED') and t.slot_date between :from and :to
                ) visits
                group by day
                """)
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList();

        Map<LocalDate, long[]> traffic = new HashMap<>();
        for (Object[] row : rows) {
            traffic.put(LocalDate.parse((String) row[0]), new long[] { number(row[1]), number(row[2]) });
        }
        return traffic;
    }

    // Los 5 movimientos más recientes entre ventas, reservaciones e inscripciones a eventos
    private List<RecentActivity> recentActivity() {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                select type, title, responsible, to_char(happened_at at time zone 'America/Mexico_City', 'HH24MI'), status
                from (
                    (select 'SALE' as type, s.folio as title,
                            trim(coalesce(u.first_name, '') || ' ' || coalesce(u.last_name, '')) as responsible,
                            s.created_at as happened_at, s.status
                     from sale s
                     left join app_user u on u.id = s.cashier_id
                     order by s.created_at desc limit 5)
                    union all
                    (select 'RESERVATION', coalesce(r.institution, r.contact_name) || ' · ' || r.visitor_count || ' personas',
                            r.contact_name, r.created_at, r.status
                     from reservation r
                     order by r.created_at desc limit 5)
                    union all
                    (select 'REGISTRATION', e.title, p.name, p.registered_at, 'REGISTERED'
                     from participant p
                     join registration_form f on f.id = p.form_id
                     join event e on e.id = f.event_id
                     order by p.registered_at desc limit 5)
                ) movements
                order by happened_at desc
                limit 5
                """)
                .getResultList();

        return rows.stream()
                .map(row -> new RecentActivity((String) row[0], (String) row[1], (String) row[2], time((String) row[3]), (String) row[4]))
                .toList();
    }

    // Sin dos puntos en el SQL para que Hibernate no los lea como parámetro
    private static String time(String hhmm) {
        return hhmm.substring(0, 2) + ":" + hhmm.substring(2);
    }

    private static long total(Map<LocalDate, long[]> traffic, LocalDate day) {
        long[] counts = traffic.getOrDefault(day, new long[2]);
        return counts[0] + counts[1];
    }

    private static long number(Object value) {
        return value == null ? 0 : ((Number) value).longValue();
    }
}
