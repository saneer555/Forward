package com.forwardos.upload;

import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.dto.UploadResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * File upload REST endpoint.
 */
@RestController
@RequestMapping("/api/documents")
public class FileUploadController {

    private final DocumentService documentService;

    public FileUploadController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping("/upload")
    public ResponseEntity<UploadResponse> upload(@RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(new UploadResponse(null, null, null, "File is empty"));
        }

        DocumentProcessingState state = documentService.uploadDocument(file);

        return ResponseEntity.ok(new UploadResponse(
                state.getDocumentId(),
                state.getId(),
                file.getOriginalFilename(),
                "Document uploaded successfully. Processing started."
        ));
    }
}
