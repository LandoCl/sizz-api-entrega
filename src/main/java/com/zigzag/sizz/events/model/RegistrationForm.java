package com.zigzag.sizz.events.model;

import java.time.Instant;
import java.util.UUID;

import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "registration_form")
public class RegistrationForm {

    @Id
    private UUID id;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "is_open", nullable = false)
    private boolean open;

    @Column(name = "closes_at")
    private Instant closesAt;

    protected RegistrationForm() {
    }

    //la inscripción empieza en cuanto el evento está publicado
    public RegistrationForm(UUID eventId) {
        this.id = UuidV7.generate();
        this.eventId = eventId;
        this.open = true;
    }

    public UUID getId() { return id; }

    public UUID getEventId() { return eventId; }

    public boolean isOpen() { return open; }

    public Instant getClosesAt() { return closesAt; }
}