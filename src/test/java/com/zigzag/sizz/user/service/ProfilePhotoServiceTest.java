package com.zigzag.sizz.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.zigzag.sizz.common.UuidV7;
import com.zigzag.sizz.common.service.LocalStorageService;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

class ProfilePhotoServiceTest {
    @TempDir Path storageDirectory;

    @Test
    void storesAndReplacesOnlyTheCurrentUsersPhoto() throws IOException {
        var photos = new ProfilePhotoService(new LocalStorageService(storageDirectory.toString()));
        var userId = UuidV7.generate();
        var otherUserId = UuidV7.generate();

        assertNull(photos.find(userId));
        photos.replace(userId, image(1024, 768));
        try (var input = photos.find(userId).getInputStream()) {
            BufferedImage stored = ImageIO.read(input);
            assertEquals(512, stored.getWidth());
            assertEquals(384, stored.getHeight());
        }

        photos.replace(userId, image(40, 20));
        assertNull(photos.find(otherUserId));
        try (var input = photos.find(userId).getInputStream()) {
            assertEquals(40, ImageIO.read(input).getWidth());
        }
    }

    @Test
    void invalidImageDoesNotReplaceAnExistingPhoto() throws IOException {
        var photos = new ProfilePhotoService(new LocalStorageService(storageDirectory.toString()));
        var userId = UuidV7.generate();
        photos.replace(userId, image(60, 40));

        var invalid = new MockMultipartFile("file", "avatar.png", "image/png", new byte[] {1, 2, 3});
        assertThrows(IllegalArgumentException.class, () -> photos.replace(userId, invalid));
        try (var input = photos.find(userId).getInputStream()) {
            assertEquals(60, ImageIO.read(input).getWidth());
        }
    }

    private MockMultipartFile image(int width, int height) throws IOException {
        var png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB), "png", png);
        return new MockMultipartFile("file", "avatar.png", "image/png", png.toByteArray());
    }
}
