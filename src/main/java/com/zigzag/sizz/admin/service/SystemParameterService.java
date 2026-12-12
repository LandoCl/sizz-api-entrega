package com.zigzag.sizz.admin.service;

import com.zigzag.sizz.admin.dto.SystemParameterResponse;
import com.zigzag.sizz.admin.dto.UpdateParameterRequest;
import com.zigzag.sizz.admin.model.SystemParameter;
import com.zigzag.sizz.admin.repository.SystemParameterRepository;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class SystemParameterService {
    private static final ZoneId MUSEUM_ZONE = ZoneId.of("America/Mexico_City");
    private static final String LEGACY_GUIDE_CAPACITY = "guide_max_capacity";
    private static final String MUSEUM_MAX_CAPACITY = "museum_max_capacity";
    private final SystemParameterRepository systemParameterRepository;
    private final UserRepository userRepository;

    private final JdbcClient jdbc;

    public SystemParameterService(JdbcClient jdbc, SystemParameterRepository systemParameterRepository, UserRepository userRepository) {
        this.jdbc = jdbc;
        this.systemParameterRepository = systemParameterRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<SystemParameterResponse> getAll() {
        return systemParameterRepository.findAll()
                .stream()
                .filter(parameter -> !LEGACY_GUIDE_CAPACITY.equals(parameter.getParamKey()))
                .map(SystemParameterResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public SystemParameterResponse getByKey(String key) {
        rejectLegacyGuideCapacity(key);
        return systemParameterRepository.findByParamKey(key)
                .map(SystemParameterResponse::fromEntity)
                .orElseThrow(() -> new IllegalArgumentException("No se encontró el parámetro solicitado."));
    }

    @Transactional
    public SystemParameterResponse update(String key, UpdateParameterRequest request, String userEmail) {
        rejectLegacyGuideCapacity(key);
        SystemParameter param = systemParameterRepository.findByParamKeyForUpdate(key)
                .orElseThrow(() -> new IllegalArgumentException("No se encontró el parámetro solicitado."));

        User updatedBy = userEmail != null ? userRepository.findByEmail(userEmail).orElse(null) : null;

        String value = validatedValue(key, request.paramValue());
        if (MUSEUM_MAX_CAPACITY.equals(key)) {
            systemParameterRepository.flush();
            int limit = Integer.parseInt(value);
            LocalDate today = LocalDate.now(MUSEUM_ZONE);
            boolean belowCurrentOccupancy = jdbc.sql("""
                    SELECT COALESCE(SUM(visitors), 0) > :limit FROM guide_ticket_access
                    WHERE visit_date = :today AND exited_at IS NULL
                    """).param("limit", limit).param("today", today).query(Boolean.class).single();
            if (belowCurrentOccupancy) throw new IllegalArgumentException(
                    "El aforo no puede ser menor a la cantidad de personas que están dentro del museo.");
            var counts = jdbc.sql("""
                    SELECT reserved_count FROM time_slot WHERE activity_id IS NULL AND slot_date >= :today
                    ORDER BY id FOR UPDATE
                    """).param("today", today).query(Integer.class).list();
            if (counts.stream().anyMatch(count -> count > limit)) throw new IllegalArgumentException(
                    "El aforo no puede ser menor a las personas reservadas en una franja vigente.");
            jdbc.sql("UPDATE schedule_template SET max_capacity = :limit WHERE activity_id IS NULL")
                    .param("limit", limit).update();
            jdbc.sql("""
                    UPDATE time_slot slot SET capacity_override = NULL
                    WHERE slot.activity_id IS NULL AND slot.slot_date >= :today AND slot.capacity_override IS NOT NULL
                    AND NOT EXISTS (SELECT 1 FROM time_slot_audit audit
                        WHERE audit.time_slot_id = slot.id AND audit.action = 'EXCEPTION_CREATED')
                    """).param("today", today).update();
            jdbc.sql("""
                    UPDATE time_slot SET max_capacity = LEAST(COALESCE(capacity_override, :limit), :limit),
                      status = CASE WHEN status = 'CLOSED' THEN 'CLOSED'
                        WHEN reserved_count = LEAST(COALESCE(capacity_override, :limit), :limit) THEN 'FULL'
                        ELSE 'AVAILABLE' END
                    WHERE activity_id IS NULL AND slot_date >= :today
                    """).param("limit", limit).param("today", today).update();
        }
        param.setParamValue(value);
        param.setUpdatedBy(updatedBy);
        param.setUpdatedAt(Instant.now());

        return SystemParameterResponse.fromEntity(systemParameterRepository.saveAndFlush(param));
    }

    private void rejectLegacyGuideCapacity(String key) {
        if (LEGACY_GUIDE_CAPACITY.equals(key)) {
            throw new IllegalArgumentException("Consulta el parámetro Aforo máximo del museo en Configuración.");
        }
    }

    private String validatedValue(String key, String value) {
        if (!MUSEUM_MAX_CAPACITY.equals(key)) return value;

        try {
            int capacity = Integer.parseInt(value.trim());
            if (capacity > 0) return Integer.toString(capacity);
        } catch (NumberFormatException ignored) {
            // The same message applies to all invalid capacities.
        }
        throw new IllegalArgumentException("El aforo máximo debe ser un número entero mayor que cero y de hasta 2,147,483,647 personas.");
    }
}
