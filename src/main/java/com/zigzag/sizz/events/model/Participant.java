package com.zigzag.sizz.events.model;

import java.time.Instant;
import java.util.UUID;

import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "participant")
public class Participant {

    @Id
    private UUID id;

    @Column(name = "form_id", nullable = false)
    private UUID formId;

    @Column(nullable = false, length = 25)
    private String folio;

    @Column(nullable = false, length = 300)
    private String name;

    @Column(nullable = false, length = 320)
    private String email;

    @Column(length = 20)
    private String phone;

    @Column(name = "privacy_accepted", nullable = false)
    private boolean privacyAccepted;

    @Column(name = "registered_at", nullable = false)
    private Instant registeredAt;

    protected Participant() {
    }

    public Participant(UUID formId, String folio, String name, String email, String phone) {
        this.id = UuidV7.generate();
        this.formId = formId;
        this.folio = folio;
        this.name = name;
        this.email = email;
        this.phone = phone;
        // Sin aceptar el aviso de privacidad no se llega hasta aquí (lo valida RegistrationRequest)
        this.privacyAccepted = true;
        this.registeredAt = Instant.now();
    }

    public UUID getId() { return id; }

    public UUID getFormId() { return formId; }

    public String getFolio() { return folio; }

    public String getName() { return name; }

    public String getEmail() { return email; }

    public String getPhone() { return phone; }

    public Instant getRegisteredAt() { return registeredAt; }
}