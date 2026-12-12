package com.zigzag.sizz.user.service;

import com.zigzag.sizz.common.service.StorageService;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProfilePhotoService {
    private static final long MAX_BYTES = 5 * 1024 * 1024;
    private static final long MAX_PIXELS = 32_000_000;
    private static final int MAX_AVATAR_SIDE = 512;

    private final StorageService storage;

    public ProfilePhotoService(@Qualifier("profilePhotosStorageService") StorageService storage) {
        this.storage = storage;
    }

    public Resource find(UUID userId) {
        try {
            return storage.download(storageKey(userId));
        } catch (IllegalArgumentException missing) {
            return null;
        }
    }

    public void replace(UUID userId, MultipartFile file) {
        if (file.isEmpty() || file.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("Selecciona una imagen de hasta 5 MB.");
        }

        BufferedImage source = readImage(file);
        double scale = Math.min(1.0, (double) MAX_AVATAR_SIDE / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage avatar = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = avatar.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }

        ByteArrayOutputStream png = new ByteArrayOutputStream();
        try {
            if (!ImageIO.write(avatar, "png", png)) {
                throw new IllegalStateException("No se pudo preparar la foto de perfil.");
            }
        } catch (IOException error) {
            throw new IllegalStateException("No se pudo preparar la foto de perfil.", error);
        }
        storage.upload(storageKey(userId), png.toByteArray(), MediaType.IMAGE_PNG_VALUE);
    }

    private BufferedImage readImage(MultipartFile file) {
        try (var stream = file.getInputStream(); var input = new MemoryCacheImageInputStream(stream)) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Selecciona una imagen JPG o PNG válida.");
            }

            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("jpeg") && !format.equals("png")) {
                    throw new IllegalArgumentException("Selecciona una imagen JPG o PNG válida.");
                }
                reader.setInput(input, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new IllegalArgumentException("La resolución de la imagen supera los 32 megapíxeles.");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException error) {
            throw new IllegalArgumentException("No se pudo leer la imagen. Selecciona un JPG o PNG válido.", error);
        }
    }

    private String storageKey(UUID userId) {
        return userId + ".png";
    }
}
