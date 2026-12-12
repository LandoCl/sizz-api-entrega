package com.zigzag.sizz.events.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.events.model.Participant;

public record ParticipantResponse(UUID id, String folio, String name, String email, String phone, Instant registeredAt,  List<Answer> answers, boolean paid) {
     public record Answer(UUID fieldId, String label, String value, boolean file) {
    }

    public static ParticipantResponse fromEntity(Participant participant, List<Answer> answers, boolean paid) {
        return new ParticipantResponse(
                participant.getId(),
                participant.getFolio(),
                participant.getName(),
                participant.getEmail(),
                participant.getPhone(),
                participant.getRegisteredAt(),
                answers,
                paid
        );
    }
}