package com.forwardos.web;

import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.dto.DocumentStatusDto;
import com.forwardos.orchestrator.DocumentStateService;
import com.forwardos.storage.B2StorageService;
import com.forwardos.upload.DocumentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * JSON API for live status polling from the dashboard JavaScript.
 */
@RestController
@RequestMapping("/api/documents")
public class StatusPollingController {

    private final DocumentStateService stateService;
    private final DocumentService documentService;
    private final B2StorageService b2StorageService;

    public StatusPollingController(DocumentStateService stateService,
                                    DocumentService documentService,
                                    B2StorageService b2StorageService) {
        this.stateService = stateService;
        this.documentService = documentService;
        this.b2StorageService = b2StorageService;
    }

    /**
     * Get current status of a single document (for polling).
     */
    @GetMapping("/{documentId}/status")
    public ResponseEntity<DocumentProcessingState> getStatus(@PathVariable UUID documentId) {
        return stateService.findByDocumentId(documentId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Get all documents with status (for dashboard refresh).
     * Supports pagination via query parameters.
     */
    @GetMapping("/all")
    public ResponseEntity<List<DocumentStatusDto>> getAllDocuments(
            @RequestParam(name = "limit", defaultValue = "50") int limit,
            @RequestParam(name = "offset", defaultValue = "0") int offset) {

        // Enforce reasonable limits
        limit = Math.min(Math.max(limit, 1), 100);
        offset = Math.max(offset, 0);

        List<DocumentStatusDto> allDocs = documentService.getDocumentsWithStatus();

        // Simple pagination
        int start = Math.min(offset, allDocs.size());
        int end = Math.min(start + limit, allDocs.size());

        return ResponseEntity.ok(allDocs.subList(start, end));
    }

    /**
     * GET /api/documents/{documentId}/download — returns pre-signed B2 URL or local path.
     */
    @GetMapping("/{documentId}/download")
    public ResponseEntity<Map<String, String>> download(@PathVariable UUID documentId) {
        var state = stateService.findByDocumentId(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found: " + documentId));

        String fileUrl = state.getGeneratedFileUrl();
        if (fileUrl == null || fileUrl.isBlank()) {
            fileUrl = state.getOriginalFileUrl();
        }
        if (fileUrl == null || fileUrl.isBlank()) {
            return ResponseEntity.notFound().build();
        }

        String downloadUrl;
        if (b2StorageService.isB2Enabled() && fileUrl.startsWith("http")) {
            // Extract key from full URL to generate fresh pre-signed URL
            String[] parts = fileUrl.split("/", 5);
            String key = parts.length >= 5 ? parts[4] : fileUrl;
            downloadUrl = b2StorageService.generatePresignedUrl(key);
        } else {
            downloadUrl = fileUrl;
        }

        return ResponseEntity.ok(Map.of("url", downloadUrl, "filename", documentId + ".pdf"));
    }
}
