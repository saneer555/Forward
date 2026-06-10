package com.forwardos.storage;

import org.apache.commons.io.FilenameUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import java.util.UUID;

@Service
public class B2StorageService {

    private static final Logger log = LoggerFactory.getLogger(B2StorageService.class);

    private final String keyId;
    private final String appKey;
    private final String bucketName;
    private final String endpoint;
    private final S3Client s3Client;
    private final S3Presigner presigner;
    private final boolean b2Enabled;

    public B2StorageService(
            @Value("${B2_APPLICATION_KEY_ID:}") String keyId,
            @Value("${B2_APPLICATION_KEY:}") String appKey,
            @Value("${B2_BUCKET_NAME:forwardos-documents}") String bucketName,
            @Value("${B2_ENDPOINT:https://s3.us-west-004.backblazeb2.com}") String endpoint) {
        this.keyId = keyId;
        this.appKey = appKey;
        this.bucketName = bucketName;
        this.endpoint = endpoint;
        this.b2Enabled = !keyId.isBlank() && !appKey.isBlank();

        if (b2Enabled) {
            AwsBasicCredentials creds = AwsBasicCredentials.create(keyId, appKey);
            StaticCredentialsProvider credProvider = StaticCredentialsProvider.create(creds);

            this.s3Client = S3Client.builder()
                    .credentialsProvider(credProvider)
                    .endpointOverride(URI.create(endpoint))
                    .region(Region.US_EAST_1)
                    .forcePathStyle(true)
                    .build();

            this.presigner = S3Presigner.builder()
                    .credentialsProvider(credProvider)
                    .endpointOverride(URI.create(endpoint))
                    .region(Region.US_EAST_1)
                    .build();
            log.info("B2 storage enabled: bucket={}", bucketName);
        } else {
            this.s3Client = null;
            this.presigner = null;
            log.info("B2 storage disabled (B2_APPLICATION_KEY_ID not set). Using local filesystem fallback.");
        }
    }

    public boolean isB2Enabled() {
        return b2Enabled;
    }

    /**
     * Upload bytes to B2 with retry (up to 3 attempts, exponential backoff).
     */
    public String upload(String key, byte[] bytes, String contentType) {
        if (!b2Enabled) {
            throw new IllegalStateException("B2 not configured");
        }
        int attempts = 0;
        while (true) {
            try {
                PutObjectRequest req = PutObjectRequest.builder()
                        .bucket(bucketName)
                        .key(key)
                        .contentType(contentType)
                        .contentLength((long) bytes.length)
                        .build();
                s3Client.putObject(req, RequestBody.fromBytes(bytes));
                log.info("B2 upload success: key={}", key);
                return endpoint + "/" + bucketName + "/" + key;
            } catch (Exception e) {
                attempts++;
                if (attempts >= 3) {
                    throw new RuntimeException("B2 upload failed after 3 attempts for key=" + key, e);
                }
                long delay = (long) Math.pow(2, attempts) * 500L;
                log.warn("B2 upload attempt {} failed: {}. Retrying in {}ms", attempts, e.getMessage(), delay);
                try { Thread.sleep(delay); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; }
            }
        }
        throw new RuntimeException("B2 upload interrupted");
    }

    /**
     * Upload an InputStream to B2.
     */
    public String upload(String key, InputStream inputStream, long contentLength, String contentType) throws IOException {
        return upload(key, inputStream.readAllBytes(), contentType);
    }

    /**
     * Generate a pre-signed GET URL valid for 1 hour.
     */
    public String generatePresignedUrl(String key) {
        if (!b2Enabled || presigner == null) {
            throw new IllegalStateException("B2 not configured");
        }
        GetObjectRequest getReq = GetObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .build();
        GetObjectPresignRequest presignReq = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofHours(1))
                .getObjectRequest(getReq)
                .build();
        return presigner.presignGetObject(presignReq).url().toString();
    }

    /**
     * Download bytes from B2.
     */
    public byte[] download(String key) {
        if (!b2Enabled) {
            throw new IllegalStateException("B2 not configured");
        }
        GetObjectRequest req = GetObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .build();
        return s3Client.getObjectAsBytes(req).asByteArray();
    }

    /**
     * Build the B2 key for an original uploaded file.
     * Pattern: {tenantId}/originals/{documentId}/{filename}
     */
    public static String originalKey(UUID tenantId, UUID documentId, String filename) {
        String safe = FilenameUtils.getName(filename);
        return tenantId + "/originals/" + documentId + "/" + safe;
    }

    /**
     * Build the B2 key for a generated PDF.
     * Pattern: {tenantId}/generated/{documentId}/{timestamp}.pdf
     */
    public static String generatedKey(UUID tenantId, UUID documentId) {
        return tenantId + "/generated/" + documentId + "/" + System.currentTimeMillis() + ".pdf";
    }
}
