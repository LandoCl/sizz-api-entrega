package com.zigzag.sizz.events.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.zigzag.sizz.events.model.EventImage;

public interface EventImageRepository extends JpaRepository<EventImage, UUID> {

    List<EventImage> findByEventIdOrderByPositionAsc(UUID eventId);

    // Una sola consulta para las imágenes de todos los eventos de una lista
    List<EventImage> findByEventIdInOrderByPositionAsc(Collection<UUID> eventIds);

    Optional<EventImage> findByIdAndEventId(UUID id, UUID eventId);
}