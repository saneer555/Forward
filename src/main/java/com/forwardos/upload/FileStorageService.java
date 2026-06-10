package com.forwardos.upload;

import com.forwardos.storage.B2StorageService;
import org.apache.commons.io.FilenameUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * File storage service — delegates to Backblaze B2 when configured,
 * falls back to local filesystem for development.
 */
@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    private final Path uploadDir;
    private final B2StorageService b2;

    public FileStorageService(
            @Value("${app.storage.upload-dir:./uploads}") String uploadDir,
            B2StorageService b2) {
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.b2 = b2;
        try {
            Files.createDirectories(this.uploadDir);
            log.info("Upload directory: {}", this.uploadDir);
        } catch (IOException e) {
            throw new RuntimeException("Could not create upload directory: " + this.uploadDir, e);
        }
    }

    /**
     * Store a file. Uses B2 when configured, falls back to local filesystem.
     * Returns the storage path/URL stored in the Document record.
     */
    public String storeOriginal(MultipartFile file, UUID tenantId, UUID documentId) throws IOException {
        String originalFilename = FilenameUtils.getName(file.getOriginalFilename());
        if (originalFilename == null || originalFilename.isBlank()) {
            originalFilename = UUID.randomUUID().toString();
        }

        if (b2.isB2Enabled()) {
            String key = B2StorageService.originalKey(tenantId, documentId, originalFilename);
            return b2.upload(key, file.getInputStream(), file.getSize(), file.getContentType());
        } else {
            // Local fallback
            Path tenantDir = uploadDir.resolve(tenantId.toString()).resolve("originals").resolve(documentId.toString());
            Files.createDirectories(tenantDir);
            Path target = tenantDir.resolve(originalFilename);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            log.info("Stored locally: {}", target);
            return target.toString();
        }
    }

    /**
     * Store bytes directly as an original file. Used by email ingestion and other byte-based flows.
     */
    public String storeOriginalBytes(byte[] bytes, String originalFilename, UUID tenantId, UUID documentId, String contentType) throws IOException {
        String safeName = originalFilename == null || originalFilename.isBlank() ? UUID.randomUUID().toString() : FilenameUtils.getName(originalFilename);

        if (b2.isB2Enabled()) {
            String key = B2StorageService.originalKey(tenantId, documentId, safeName);
            return b2.upload(key, bytes, contentType);
        } else {
            Path tenantDir = uploadDir.resolve(tenantId.toString()).resolve("originals").resolve(documentId.toString());
            Files.createDirectories(tenantDir);
            Path target = tenantDir.resolve(safeName);
            Files.write(target, bytes);
            log.info("Stored locally: {}", target);
            return target.toString();
        }
    }

    /**
     * Legacy method kept for backward compatibility.
     */
    public String store(MultipartFile file, UUID tenantId) throws IOException {
        return storeOriginal(file, tenantId, UUID.randomUUID());
    }

    /**
     * Read file bytes — handles both B2 URLs and local filesystem paths.
     */
    public byte[] readBytes(String storagePath) throws IOException {
        if (b2.isB2Enabled() && storagePath.startsWith("http")) {
            // Extract key from URL: format is https://endpoint/bucket/key
            String key = extractKeyFromUrl(storagePath);
            return b2.download(key);
        }
        return Files.readAllBytes(Paths.get(storagePath));
    }

    /**
     * Get the full filesystem path for a stored file (local storage only).
     */
    public Path getFilePath(String storagePath) {
        return Paths.get(storagePath);
    }

    private String extractKeyFromUrl(String url) {
        // URL format: https://endpoint/bucket/key
        // Split by "/" taking up to 5 parts: ["https:", "", "endpoint", "bucket", "key..."]
        String[] parts = url.split("/", 5);
        return parts.length >= 5 ? parts[4] : url;
    }
}
