package com.zigzag.sizz.events.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.zigzag.sizz.events.model.ParticipantAnswer;

public interface ParticipantAnswerRepository extends JpaRepository<ParticipantAnswer, UUID> {

    // si ya tiene respuestas, la pregunta no se borra ni cambia de tipo
    boolean existsByFieldId(UUID fieldId);

    // una sola consulta para toda la lista de inscritos
    List<ParticipantAnswer> findByParticipantIdIn(Collection<UUID> participantIds);
    //para descargar el documento
    Optional<ParticipantAnswer> findByParticipantIdAndFieldId(UUID participantId, UUID fieldId);
}