package com.zigzag.sizz.ticketboot.repository;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class GuideTicketAccessRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public GuideTicketAccessRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Set<String> findEnteredFolios(Collection<String> folios) {
        if (folios.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(jdbc.queryForList("""
                select distinct folio from guide_ticket_access where folio in (:folios)
                """, Map.of("folios", folios), String.class));
    }
}
