package com.zigzag.sizz.events.repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.zigzag.sizz.events.model.Participant;

import jakarta.persistence.LockModeType;

public interface ParticipantRepository extends JpaRepository<Participant, UUID> {

    boolean existsByFormIdAndEmailIgnoreCase(UUID formId, String email);

    long countByFormId(UUID formId);

    // Para armar el siguiente folio del día
    long countByFolioStartingWith(String prefix);

    List<Participant> findByFormIdOrderByRegisteredAtDesc(UUID formId);

    // Bloquea la inscripción mientras se cobra para no cobrarla dos veces
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Participant p where p.folio = :folio")
    Optional<Participant> findByFolioForUpdate(@Param("folio") String folio);

    Optional<Participant> findByFolio(String folio);

    // Inscritos del formulario que ya pagaron en taquilla
    @Query(value = """
        select s.participant_id from sale s
        join participant p on p.id = s.participant_id
        where p.form_id = :formId and s.status = 'COMPLETED'
        """, nativeQuery = true)
    Set<UUID> findPaidIds(@Param("formId") UUID formId);
}
