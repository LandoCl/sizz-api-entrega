package com.zigzag.sizz.events.model;

import java.time.Instant;
import java.util.UUID;

import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "event_image")
public class EventImage {

    @Id
    private UUID id;

    // UUID simple, como created_by en Event: la llave foránea la cuida la base
    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    // Nombre del archivo dentro del bucket de RustFS
    @Column(name = "storage_key", nullable = false, length = 120)
    private String storageKey;

    @Column(name = "media_type", nullable = false, length = 40)
    private String mediaType;

    @Column(name = "size_bytes", nullable = false)
    private int sizeBytes;

    // Orden en la galería; la de menor posición es la portada
    @Column(nullable = false)
    private int position;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected EventImage() {
    }

    public EventImage(UUID eventId, String storageKey, String mediaType, int sizeBytes, int position) {
        this.id = UuidV7.generate();
        this.eventId = eventId;
        this.storageKey = storageKey;
        this.mediaType = mediaType;
        this.sizeBytes = sizeBytes;
        this.position = position;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }

    public UUID getEventId() { return eventId; }

    public String getStorageKey() { return storageKey; }

    public String getMediaType() { return mediaType; }

    public int getSizeBytes() { return sizeBytes; }

    public int getPosition() { return position; }

    public Instant getCreatedAt() { return createdAt; }

    public void moveTo(int position) {
        this.position = position;
    }
}