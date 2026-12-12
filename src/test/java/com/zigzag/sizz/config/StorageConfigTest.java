package com.zigzag.sizz.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;

import com.zigzag.sizz.common.service.StorageService;

class StorageConfigTest {
    @TempDir
    Path storageRoot;

    @Test
    void scholarshipStorageCanReadFilesFromTheConfiguredLegacyRoot() throws IOException {
        assertScholarshipFileCanBeRead(storageRoot, true);
    }

    @Test
    void scholarshipStorageFallbackUsesTheConfiguredLegacyRoot() throws IOException {
        assertScholarshipFileCanBeRead(storageRoot, false);
    }

    private void assertScholarshipFileCanBeRead(Path root, boolean loadApplicationProperties) throws IOException {
        byte[] expected = "%PDF-legacy".getBytes();
        Files.write(root.resolve("legacy.pdf"), expected);

        try (var context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", Map.of(
                    "sizz.storage.mode", "local",
                    "sizz.storage.local-path", root.toString())));
            if (loadApplicationProperties) {
                context.getEnvironment().getPropertySources().addLast(
                        new ResourcePropertySource("application", new ClassPathResource("application.properties")));
            }
            context.register(StorageConfig.class);
            context.refresh();

            StorageService storage = context.getBean("scholarshipStorageService", StorageService.class);
            assertArrayEquals(expected, storage.download("legacy.pdf").getContentAsByteArray());
        }
    }
}