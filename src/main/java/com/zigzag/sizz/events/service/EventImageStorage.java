package com.zigzag.sizz.events.service;

import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.zigzag.sizz.common.service.StorageKeyGenerator;
import com.zigzag.sizz.common.service.StorageService;

// Archivos de la galería de eventos, en el almacenamiento de imágenes públicas (bucket sizz-public-images)
@Component
public class EventImageStorage {

    private final StorageService storage;

    public EventImageStorage(@Qualifier("publicImagesStorageService") StorageService storage) {
        this.storage = storage;
    }

    // Sube la imagen y regresa su llave (lo que se guarda en la base)
    public String save(byte[] bytes, String mediaType, String extension, UUID uploadedBy) {
        String key = StorageKeyGenerator.generateKey("EVT", uploadedBy, extension);
        storage.upload(key, bytes, mediaType);
        return key;
    }

    // null si el archivo ya no existe
    public Resource load(String key) {
        try {
            return storage.download(key);
        } catch (IllegalArgumentException missing) {
            return null;
        }
    }

    // Borra hasta que la base confirma; si la transacción falla, los archivos siguen ahí
    public void deleteAfterCommit(List<String> keys) {
        if (keys.isEmpty()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                keys.forEach(key -> {
                    try {
                        storage.delete(key);
                    } catch (RuntimeException ignored) {
                        // Un archivo huérfano no rompe nada; solo ocupa espacio
                    }
                });
            }
        });
    }
}