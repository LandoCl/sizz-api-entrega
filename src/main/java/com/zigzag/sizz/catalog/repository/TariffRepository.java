package com.zigzag.sizz.catalog.repository;

import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.catalog.model.Tariff;
import com.zigzag.sizz.catalog.model.VisitorType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TariffRepository extends JpaRepository<Tariff, UUID> {

    List<Tariff> findByActivityAndActiveTrue(Activity activity);

    List<Tariff> findByActiveTrue();

    List<Tariff> findByActivityIsNullAndActiveTrue();

    @EntityGraph(attributePaths = {"activity", "visitorType"})
    List<Tariff> findAllByOrderByCreatedAtDescIdDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Tariff t WHERE t.id = :id")
    Optional<Tariff> findByIdForUpdate(@Param("id") UUID id);

    @Query(value = """
        SELECT COALESCE(SUM(i.quantity), 0)
        FROM sale_item i JOIN sale s ON s.id = i.sale_id
        WHERE i.tariff_id = :id AND s.status = 'COMPLETED'
        """, nativeQuery = true)
    long countSoldTickets(@Param("id") UUID id);

    boolean existsByInternalCodeAndIdNot(String internalCode, UUID id);

    /**
     * Verifica si ya existe una tarifa activa para la misma combinación
     * (activity, visitorType) cuyo rango de vigencia se solape con el rango dado.
     * Dos rangos se solapan cuando: existente.validFrom <= nuevoUntil  Y  existente.validUntil >= nuevoFrom
     * Se ignora la tarifa con el ID indicado para no bloquearse a sí misma en actualizaciones.
     */
    @Query("""
        SELECT COUNT(t) > 0 FROM Tariff t
        WHERE (t.activity = :activity OR (t.activity IS NULL AND :activity IS NULL))
          AND t.visitorType = :visitorType
          AND t.active = true
          AND t.seasonSpecial = false
          AND t.id <> :excludeId
          AND t.validFrom <= coalesce(:validUntil, t.validFrom)
          AND (t.validUntil IS NULL OR t.validUntil >= :validFrom)
        """)
    boolean existsOverlap(
            @Param("activity") Activity activity,
            @Param("visitorType") VisitorType visitorType,
            @Param("validFrom") LocalDate validFrom,
            @Param("validUntil") LocalDate validUntil,
            @Param("excludeId") UUID excludeId
    );
}
