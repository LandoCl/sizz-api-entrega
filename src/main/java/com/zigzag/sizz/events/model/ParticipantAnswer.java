package com.zigzag.sizz.events.model;

import java.util.UUID;

import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

//la respuesta de un inscrito a una pregunta, guardada como texto
@Entity
@Table(name = "participant_answer")
public class ParticipantAnswer {

    @Id
    private UUID id;

    @Column(name = "participant_id", nullable = false)
    private UUID participantId;

    @Column(name = "field_id", nullable = false)
    private UUID fieldId;

    @Column(name = "field_label", nullable = false, length = 300)
    private String fieldLabel;

    @Column(name = "answer_value", columnDefinition = "text")
    private String value;

    protected ParticipantAnswer() {
    }

    public ParticipantAnswer(UUID participantId, UUID fieldId, String fieldLabel, String value) {
        this.id = UuidV7.generate();
        this.participantId = participantId;
        this.fieldId = fieldId;
        this.fieldLabel = fieldLabel;
        this.value = value;
    }

    public UUID getParticipantId() { return participantId; }

    public UUID getFieldId() { return fieldId; }

    public String getFieldLabel() { return fieldLabel; }

    public String getValue() { return value; }
}
