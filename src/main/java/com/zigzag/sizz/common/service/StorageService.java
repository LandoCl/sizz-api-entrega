package com.zigzag.sizz.common.service;

import org.springframework.core.io.Resource;

/**
 * Abstracción de almacenamiento de archivos.
 * Permite cambiar entre almacenamiento local en disco y almacenamiento S3 (RustFS) sin modificar el negocio.
 */
public interface StorageService {

    /**
     * Sube un archivo al almacenamiento.
     *
     * @param key Identificador único del archivo (ej: "uuid.pdf")
     * @param data Bytes del archivo
     * @param contentType Tipo MIME del archivo
     */
    void upload(String key, byte[] data, String contentType);

    /**
     * Descarga un archivo del almacenamiento como Resource.
     *
     * @param key Identificador único del archivo
     * @return Resource que representa el archivo
     */
    Resource download(String key);

    /**
     * Verifica si un archivo existe en el almacenamiento.
     *
     * @param key Identificador único del archivo
     * @return true si el archivo existe
     */
    boolean exists(String key);

    /**
     * Elimina un archivo del almacenamiento.
     *
     * @param key Identificador único del archivo
     */
    void delete(String key);
}
