package com.zigzag.sizz.common.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import org.springframework.core.io.Resource;
import org.springframework.core.io.FileSystemResource;

/**
 * Implementación de StorageService que almacena archivos en el sistema de archivos local.
 */
public class LocalStorageService implements StorageService {

    private final Path storageRoot;

    public LocalStorageService(String storagePath) {
        this.storageRoot = Path.of(storagePath).toAbsolutePath().normalize();
    }

    @Override
    public void upload(String key, byte[] data, String contentType) {
        try {
            Path target = storageRoot.resolve(key).normalize();
            if (!target.startsWith(storageRoot)) {
                throw new IllegalArgumentException("Ruta de archivo no válida");
            }
            Files.createDirectories(storageRoot);
            Path temporary = Files.createTempFile(target.getParent(), ".sizz-upload-", ".tmp");
            try {
                Files.write(temporary, data);
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException exception) {
            throw new RuntimeException("No se pudo guardar el archivo", exception);
        }
    }

    @Override
    public Resource download(String key) {
        Path location = storageRoot.resolve(key).normalize();
        if (!location.startsWith(storageRoot) || !Files.isRegularFile(location)) {
            throw new IllegalArgumentException("Archivo no encontrado");
        }
        return new FileSystemResource(location);
    }

    @Override
    public boolean exists(String key) {
        Path location = storageRoot.resolve(key).normalize();
        return location.startsWith(storageRoot) && Files.isRegularFile(location);
    }

    @Override
    public void delete(String key) {
        try {
            Path location = storageRoot.resolve(key).normalize();
            if (location.startsWith(storageRoot)) {
                Files.deleteIfExists(location);
            }
        } catch (IOException exception) {
            throw new RuntimeException("No se pudo eliminar el archivo", exception);
        }
    }
}
