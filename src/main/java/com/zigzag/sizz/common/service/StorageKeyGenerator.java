package com.zigzag.sizz.common.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Generador estandarizado de claves de almacenamiento seguro para archivos.
 * Formato: yyyy-MM-dd-HH-mm-[MODULO]-[USER_HASH]-[SUFIJO].[extension]
 *
 * Oculta el ID real de la base de datos y cualquier dato sensible mediante un hash irreversible,
 * pero permite auditoría y garantiza unicidad temporal.
 */
public final class StorageKeyGenerator {

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm").withZone(ZoneOffset.UTC);

    private StorageKeyGenerator() {}

    /**
     * Genera la clave de almacenamiento con el formato:
     * yyyy-MM-dd-HH-mm-[MODULO]-[USER_HASH]-[SUFIJO].[ext]
     *
     * @param moduleCode Código del módulo (ej: SCH, EXP, EVT, RES, ADM, USR, PUB)
     * @param userId Identificador del usuario (se procesa mediante hash para no exponerlo)
     * @param extension Extensión segura determinada por la firma del archivo (ej: ".pdf")
     * @return Clave segura para RustFS / S3 / Almacenamiento local
     */
    public static String generateKey(String moduleCode, UUID userId, String extension) {
        String timestamp = DATE_TIME_FORMATTER.format(Instant.now());
        String userHash = hashUser(userId);
        String entropy = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String cleanExtension = extension.startsWith(".") ? extension : "." + extension;
        return String.format("%s-%s-%s-%s%s", timestamp, moduleCode.toUpperCase(), userHash, entropy, cleanExtension);
    }

    private static String hashUser(UUID userId) {
        if (userId == null) {
            return "anon00000000";
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(userId.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < 6; i++) { // 12 caracteres hexadecimales
                hex.append(String.format("%02x", hash[i]));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(userId.hashCode());
        }
    }
}
