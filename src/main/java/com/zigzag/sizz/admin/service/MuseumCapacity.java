package com.zigzag.sizz.admin.service;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MuseumCapacity {
    private final JdbcClient jdbc;

    public MuseumCapacity(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Integer current() {
        return jdbc.sql("SELECT CAST(NULLIF(param_value, '') AS integer) FROM system_parameter WHERE param_key = 'museum_max_capacity'")
                .query(Integer.class).optional().orElse(null);
    }

    public int lockCurrent() {
        return jdbc.sql("""
                SELECT CAST(NULLIF(param_value, '') AS integer) FROM system_parameter
                WHERE param_key = 'museum_max_capacity' FOR UPDATE
                """).query(Integer.class).optional().orElseThrow(() ->
                new ResponseStatusException(HttpStatus.CONFLICT, "Define el aforo máximo del museo en Configuración."));
    }
}
