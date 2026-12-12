package com.zigzag.sizz.ticketboot.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import com.zigzag.sizz.admin.service.MuseumCapacity;
import com.zigzag.sizz.ticketboot.dto.GuideAccessResponse;
import com.zigzag.sizz.ticketboot.dto.GuideCapacityResponse;
import com.zigzag.sizz.ticketboot.dto.GuideTicketStateResponse;
import com.zigzag.sizz.ticketboot.dto.SaleResponse;

@Service
public class GuideAccessService {
    private static final ZoneId MUSEUM_ZONE = ZoneId.of("America/Mexico_City");
    private final MuseumCapacity museumCapacity;
    private final JdbcTemplate jdbc;
    private final SaleService saleService;

    public GuideAccessService(JdbcTemplate jdbc, SaleService saleService, MuseumCapacity museumCapacity) {
        this.museumCapacity = museumCapacity;
        this.jdbc = jdbc;
        this.saleService = saleService;
    }

    @Transactional(readOnly = true)
    public GuideCapacityResponse capacity() {
        LocalDate today = LocalDate.now(MUSEUM_ZONE);
        Map<String, Object> stats = jdbc.queryForMap("""
            select coalesce(sum(case when exited_at is null then visitors else 0 end), 0)::int as current,
                   count(*)::int as entries,
                   count(*) filter (where exited_at is not null)::int as exits
            from guide_ticket_access where visit_date = ?
            """, today);
        return new GuideCapacityResponse(today, (Integer) stats.get("current"), museumCapacity.current(),
                (Integer) stats.get("entries"), (Integer) stats.get("exits"));
    }

    @Transactional(readOnly = true)
    public GuideTicketStateResponse ticketState(String rawFolio) {
        String folio = rawFolio.trim().toUpperCase(Locale.ROOT);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select visitors, exited_at from guide_ticket_access where folio = ? order by visit_date desc limit 1",
                folio);
        if (rows.isEmpty()) return new GuideTicketStateResponse("ENTRY", 0);
        Map<String, Object> row = rows.get(0);
        return new GuideTicketStateResponse(row.get("exited_at") == null ? "EXIT" : "DONE",
                ((Number) row.get("visitors")).intValue());
    }

    @Transactional
    public GuideAccessResponse scan(String rawFolio, Integer observedVisitors) {
        String folio = rawFolio.trim().toUpperCase(Locale.ROOT);
        SaleResponse sale = saleService.getByFolioForUpdate(folio);
        int visitors = sale.items().stream().mapToInt(item -> item.quantity()).sum();
        int count = observedVisitors == null ? visitors : observedVisitors;
        if (count < 1 || count > visitors) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La cantidad debe ser de 1 hasta " + visitors + " visitantes.");
        }
        LocalDate today = LocalDate.now(MUSEUM_ZONE);
        if (!"COMPLETED".equals(sale.status()) || !today.equals(sale.visitDate())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El boleto no es válido para ingresar hoy.");
        }

        List<Map<String, Object>> rows = jdbc.queryForList(
                "select id, visitors, exited_at from guide_ticket_access where folio = ? and visit_date = ? for update",
                folio, today);
        String action;
        if (rows.isEmpty()) {
            // El mismo bloqueo serializa los ingresos y los cambios del aforo en Configuración.
            int maxCapacity = museumCapacity.lockCurrent();
            int current = jdbc.queryForObject("select coalesce(sum(visitors), 0)::int from guide_ticket_access where visit_date = ? and exited_at is null", Integer.class, today);
            if ((long) current + count > maxCapacity) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "El aforo configurado de " + maxCapacity + " personas se alcanzaría.");
            }
            jdbc.update("insert into guide_ticket_access (folio, visit_date, visitors) values (?, ?, ?)",
                    folio, today, count);
            action = "ENTRY";
        } else {
            Map<String, Object> row = rows.get(0);
            if (row.get("exited_at") != null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Este boleto ya registró entrada y salida; no admite más escaneos.");
            }
            count = ((Number) row.get("visitors")).intValue();
            jdbc.update("update guide_ticket_access set exited_at = now() where id = ?", row.get("id"));
            action = "EXIT";
        }
        return new GuideAccessResponse(folio, action, count, capacity());
    }
}
