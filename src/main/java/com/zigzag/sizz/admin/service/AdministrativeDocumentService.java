package com.zigzag.sizz.admin.service;

import com.zigzag.sizz.common.UuidV7;
import com.zigzag.sizz.common.service.StorageKeyGenerator;
import com.zigzag.sizz.common.service.StorageService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.Resource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class AdministrativeDocumentService {
    private static final byte[] PDF_HEADER = "%PDF-".getBytes(StandardCharsets.US_ASCII);
    private static final long MAX_PDF_BYTES = 20L * 1024 * 1024;
    private final JdbcClient jdbc;
    private final StorageService notices;
    private final StorageService letters;

    public AdministrativeDocumentService(JdbcClient jdbc,
            @Qualifier("documentsStorageService") StorageService notices,
            @Qualifier("officialDocumentsStorageService") StorageService letters) {
        this.jdbc = jdbc;
        this.notices = notices;
        this.letters = letters;
    }

    public record Notice(UUID version) {}
    public record OfficialLetter(String folio) {}
    private record Document(UUID id, String key) {}

    public Optional<Notice> currentNotice() {
        return jdbc.sql("""
                SELECT id, storage_key FROM administrative_document WHERE document_type = 'PRIVACY_NOTICE'
                ORDER BY uploaded_at DESC, id DESC FETCH FIRST 1 ROW ONLY
                """).query((row, number) -> new Document(row.getObject("id", UUID.class), row.getString("storage_key")))
                .optional()
                .map(document -> {
                    if (!exists(notices, document.key())) {
                        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                                "El aviso de privacidad publicado no está disponible.");
                    }
                    return new Notice(document.id());
                });
    }

    public Notice publishNotice(MultipartFile file, UUID administrator) {
        var document = upload(notices, file, administrator);
        try {
            jdbc.sql("""
                    INSERT INTO administrative_document (id, storage_key, document_type)
                    VALUES (:id, :key, 'PRIVACY_NOTICE')
                    """).param("id", document.id()).param("key", document.key()).update();
        } catch (RuntimeException error) {
            discardUpload(notices, document.key(), error);
            throw error;
        }
        return new Notice(document.id());
    }

    public Resource readNotice(UUID version) {
        String key = jdbc.sql("""
                SELECT storage_key FROM administrative_document
                WHERE id = :id AND document_type = 'PRIVACY_NOTICE'
                """).param("id", version).query(String.class).optional()
                .orElseThrow(AdministrativeDocumentService::noticeNotFound);
        try {
            return notices.download(key);
        } catch (IllegalArgumentException missing) {
            throw noticeNotFound();
        } catch (RuntimeException error) {
            throw storageUnavailable(error);
        }
    }

    public OfficialLetter uploadLetter(String folio, MultipartFile file, UUID administrator) {
        String normalized = normalizeFolio(folio);
        var previous = findLetter(normalized);
        if (previous.isPresent() && exists(letters, previous.get())) throw duplicateFolio();
        var document = upload(letters, file, administrator);
        try {
            if (previous.isPresent()) {
                int changed = jdbc.sql("""
                        UPDATE administrative_document SET storage_key = :key, uploaded_at = CURRENT_TIMESTAMP
                        WHERE document_type = 'OFFICIAL_LETTER' AND folio = :folio AND storage_key = :previous
                        """).param("key", document.key()).param("folio", normalized)
                        .param("previous", previous.get()).update();
                if (changed == 0) throw duplicateFolio();
            } else {
                jdbc.sql("""
                        INSERT INTO administrative_document (id, storage_key, document_type, folio)
                        VALUES (:id, :key, 'OFFICIAL_LETTER', :folio)
                        """).param("id", document.id()).param("key", document.key()).param("folio", normalized).update();
            }
        } catch (DuplicateKeyException duplicate) {
            var conflict = duplicateFolio();
            discardUpload(letters, document.key(), conflict);
            throw conflict;
        } catch (RuntimeException error) {
            discardUpload(letters, document.key(), error);
            throw error;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int status) {
                            if (status == STATUS_ROLLED_BACK) letters.delete(document.key());
                        }
                    });
        }
        return new OfficialLetter(normalized);
    }

    public boolean hasOfficialLetters() {
        try (var keys = jdbc.sql("""
                SELECT storage_key FROM administrative_document WHERE document_type = 'OFFICIAL_LETTER'
                ORDER BY uploaded_at DESC, id DESC
                """).query(String.class).stream()) {
            return keys.anyMatch(key -> exists(letters, key));
        }
    }

    public String requireOfficialLetter(String folio) {
        String normalized = normalizeFolio(folio);
        if (findLetter(normalized).filter(key -> exists(letters, key)).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "No se encontró un oficio vigente con ese número.");
        }
        return normalized;
    }

    private Optional<String> findLetter(String normalized) {
        return jdbc.sql("""
                SELECT storage_key FROM administrative_document
                WHERE document_type = 'OFFICIAL_LETTER' AND folio = :folio
                """).param("folio", normalized).query(String.class).optional();
    }

    private static String normalizeFolio(String folio) {
        String normalized = folio.strip().toUpperCase(Locale.ROOT);
        if (normalized.isBlank() || normalized.length() > 100 || normalized.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Escribe un número de oficio válido de hasta 100 caracteres.");
        }
        return normalized;
    }

    private static Document upload(StorageService storage, MultipartFile file, UUID administrator) {
        if (file.isEmpty() || file.getSize() > MAX_PDF_BYTES) {
            throw new IllegalArgumentException("Selecciona un archivo PDF de hasta 20 MB.");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException error) {
            throw new IllegalArgumentException("No se pudo leer el PDF.", error);
        }
        if (!java.util.Arrays.equals(bytes, 0, Math.min(bytes.length, PDF_HEADER.length),
                PDF_HEADER, 0, PDF_HEADER.length)) {
            throw new IllegalArgumentException("El archivo debe ser un PDF válido.");
        }

        var document = new Document(UuidV7.generate(), StorageKeyGenerator.generateKey("ADM", administrator, ".pdf"));
        try {
            storage.upload(document.key(), bytes, MediaType.APPLICATION_PDF_VALUE);
        } catch (RuntimeException error) {
            throw storageUnavailable(error);
        }
        return document;
    }

    private static boolean exists(StorageService storage, String key) {
        try {
            return storage.exists(key);
        } catch (RuntimeException error) {
            throw storageUnavailable(error);
        }
    }

    private static void discardUpload(StorageService storage, String key, RuntimeException error) {
        try {
            storage.delete(key);
        } catch (RuntimeException cleanup) {
            error.addSuppressed(cleanup);
        }
    }

    private static ResponseStatusException noticeNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró el aviso de privacidad solicitado.");
    }

    private static ResponseStatusException duplicateFolio() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Ya hay un PDF registrado con ese número de oficio.");
    }

    private static ResponseStatusException storageUnavailable(RuntimeException error) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudo acceder a los documentos. Intenta de nuevo.", error);
    }
}
