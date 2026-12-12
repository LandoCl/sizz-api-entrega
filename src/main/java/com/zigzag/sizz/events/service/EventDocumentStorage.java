package com.zigzag.sizz.events.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.zigzag.sizz.common.service.StorageKeyGenerator;
import com.zigzag.sizz.common.service.StorageService;

// Documentos que suben los inscritos van al bucket privado de eventos
@Component
public class EventDocumentStorage {


    public static final int MAX_BYTES = 10 * 1024 * 1024;

    private final StorageService storage;

    public EventDocumentStorage(@Qualifier("eventDocsStorageService") StorageService storage) {
        this.storage = storage;
    }

    // Mismo mEtodo que becas: los primeros bytes dicen qué tipo de archivo es
    public static DocumentType detect(byte[] bytes) {
        if (bytes.length >= 5 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-') {
            return new DocumentType("application/pdf", ".pdf");
        }
        if (bytes.length >= 8 && (bytes[0] & 255) == 137 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
            return new DocumentType("image/png", ".png");
        }
        if (bytes.length >= 3 && (bytes[0] & 255) == 255 && (bytes[1] & 255) == 216 && (bytes[2] & 255) == 255) {
            return new DocumentType("image/jpeg", ".jpg");
        }
        if (bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return new DocumentType("image/webp", ".webp");
        }
        return null;
    }

    // El tipo se saca de la extensiOn de la llave, que se puso al detectar el archivo
    public static String mediaTypeOf(String key) {
        if (key.endsWith(".pdf")) return "application/pdf";
        if (key.endsWith(".png")) return "image/png";
        if (key.endsWith(".webp")) return "image/webp";
        return "image/jpeg";
    }

    // Sube el archivo y regresa su llave
    public String save(Document document) {
        String key = StorageKeyGenerator.generateKey("EVT", null, document.type().extension());
        storage.upload(key, document.bytes(), document.type().mediaType());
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

    // Si la inscripciOn no se guarda, los archivos que ya se subieron se borran
    public void deleteIfRolledBack(List<String> keys) {
        if (keys.isEmpty()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_ROLLED_BACK) {
                    return;
                }
                keys.forEach(key -> {
                    try {
                        storage.delete(key);
                    } catch (RuntimeException ignored) {

                    }
                });
            }
        });
    }

    public record DocumentType(String mediaType, String extension) {
    }

    public record Document(byte[] bytes, DocumentType type) {
    }
}
