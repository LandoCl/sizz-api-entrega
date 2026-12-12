package com.zigzag.sizz.events.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.zigzag.sizz.events.model.RegistrationForm;

public interface RegistrationFormRepository extends JpaRepository<RegistrationForm, UUID> {

    Optional<RegistrationForm> findByEventId(UUID eventId);
}