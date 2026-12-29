package com.marketplace.astu_marketplace.service;

import com.marketplace.astu_marketplace.config.AppConfig;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Safely saves and cleans up uploaded product images under app.upload.dir.
 */
public class ImageStorageService {

    public static final String URL_PREFIX = "/uploads/";
    private static final long MAX_BYTES = 5L * 1024 * 1024; // 5 MB

    private static final Set<String> ALLOWED_EXT = Set.of(".jpg", ".jpeg", ".png", ".webp", ".gif");
    private static final Map<String, String> MIME_TO_EXT = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp",
            "image/gif", ".gif"
    );

    public String save(Part part) throws IOException {
        if (part == null || part.getSize() == 0) {
            return null;
        }
        if (part.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("Image file must be 5 MB or smaller.");
        }

        String contentType = part.getContentType();
        if (contentType == null || !MIME_TO_EXT.containsKey(contentType.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Only JPG, PNG, WEBP, and GIF images are allowed.");
        }

        String ext = extractExtension(part.getSubmittedFileName(), contentType);
        String storedName = UUID.randomUUID() + ext;

        Path root = AppConfig.uploadRoot();
        Files.createDirectories(root);
        Path target = root.resolve(storedName).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Invalid upload path.");
        }

        try (InputStream in = part.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return URL_PREFIX + storedName;
    }

    public void deleteQuietly(String imagePath) {
        if (imagePath == null || !imagePath.startsWith(URL_PREFIX)) {
            return;
        }
        String name = imagePath.substring(URL_PREFIX.length());
        if (name.isBlank()) {
            return;
        }
        try {
            Path root = AppConfig.uploadRoot();
            Path target = root.resolve(name).normalize();
            if (target.startsWith(root)) {
                Files.deleteIfExists(target);
            }
        } catch (IOException ignored) {
            // Best-effort cleanup
        }
    }

    private String extractExtension(String filename, String contentType) {
        if (filename != null) {
            int dot = filename.lastIndexOf('.');
            if (dot >= 0) {
                String ext = filename.substring(dot).toLowerCase(Locale.ROOT);
                if (ALLOWED_EXT.contains(ext)) {
                    return ext;
                }
            }
        }
        return MIME_TO_EXT.get(contentType.toLowerCase(Locale.ROOT));
    }
}
