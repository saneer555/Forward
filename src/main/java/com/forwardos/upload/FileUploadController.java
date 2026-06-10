package com.forwardos.upload;

import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.domain.Tenant;
import com.forwardos.domain.enums.TenantTier;
import com.forwardos.dto.UploadResponse;
import com.forwardos.repository.DocumentRepository;
import com.forwardos.repository.TenantRepository;
import com.forwardos.security.TenantContext;
import org.apache.commons.io.FilenameUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

/**
 * File upload REST endpoint.
 */
@RestController
@RequestMapping("/api/documents")
public class FileUploadController {

    private static final Logger log = LoggerFactory.getLogger(FileUploadController.class);

    private final DocumentService documentService;
    private final TenantRepository tenantRepository;
    private final DocumentRepository documentRepository;

    public FileUploadController(DocumentService documentService,
                                TenantRepository tenantRepository,
                                DocumentRepository documentRepository) {
        this.documentService = documentService;
        this.tenantRepository = tenantRepository;
        this.documentRepository = documentRepository;
    }

    @PostMapping("/upload")
    public ResponseEntity<?> upload(@RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(new UploadResponse(null, null, null, "File is empty"));
        }

        UUID tenantId = TenantContext.requireCurrentTenant();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalStateException("Tenant not found"));

        // 15.5 Document limit check
        long currentDocCount = documentRepository.countByTenantId(tenantId);
        int limit = getMonthlyLimit(tenant.getTier());
        if (limit > 0 && currentDocCount >= limit) {
            log.warn("Tenant {} exceeded document limit {}", tenantId, limit);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Map.of("error", "Document limit exceeded. Please upgrade your plan.",
                            "upgradeUrl", "/billing"));
        }

        // 15.1 Magic Bytes validation
        byte[] magicBytes = new byte[4];
        if (file.getInputStream().read(magicBytes) < 4) {
            return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                    .body(Map.of("error", "File too small or invalid"));
        }

        if (!isValidMagicBytes(magicBytes)) {
            log.warn("Invalid file type uploaded by tenant {}: {} {} {} {}", tenantId, magicBytes[0], magicBytes[1], magicBytes[2], magicBytes[3]);
            return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                    .body(Map.of("error", "Only PDF, PNG, JPG, and TIFF are allowed"));
        }

        // 15.2 Filename sanitization
        String originalName = file.getOriginalFilename();
        String safeFilename = FilenameUtils.getName(originalName);

        DocumentProcessingState state = documentService.uploadDocument(file);

        return ResponseEntity.ok(new UploadResponse(
                state.getDocumentId(),
                state.getId(),
                safeFilename,
                "Document uploaded successfully. Processing started."
        ));
    }

    private boolean isValidMagicBytes(byte[] b) {
        // PDF: %PDF
        if (b[0] == 0x25 && b[1] == 0x50 && b[2] == 0x44 && b[3] == 0x46) return true;
        // PNG: \x89PNG
        if (b[0] == (byte) 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47) return true;
        // JPEG: FF D8 FF
        if (b[0] == (byte) 0xFF && b[1] == (byte) 0xD8 && b[2] == (byte) 0xFF) return true;
        // TIFF: II*. or MM.*
        if (b[0] == 0x49 && b[1] == 0x49 && b[2] == 0x2A && b[3] == 0x00) return true;
        if (b[0] == 0x4D && b[1] == 0x4D && b[2] == 0x00 && b[3] == 0x2A) return true;
        return false;
    }

    private int getMonthlyLimit(TenantTier tier) {
        return switch (tier) {
            case STARTER -> 100;
            case GROWTH -> 1000;
            case ENTERPRISE -> -1; // Unlimited
        };
    }
}
