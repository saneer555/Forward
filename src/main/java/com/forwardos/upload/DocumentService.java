package com.forwardos.upload;

import com.forwardos.domain.Document;
import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.domain.Tenant;
import com.forwardos.domain.enums.ProcessingStep;
import com.forwardos.dto.DocumentStatusDto;
import com.forwardos.orchestrator.DocumentStateService;
import com.forwardos.orchestrator.OrchestrationEventPublisher;
import com.forwardos.repository.DocumentRepository;
import com.forwardos.repository.TenantRepository;
import com.forwardos.security.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Document service — handles upload, creates document + processing state records,
 * and triggers the orchestrator pipeline.
 */
@Service
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);

    private final FileStorageService fileStorage;
    private final DocumentRepository documentRepo;
    private final TenantRepository tenantRepo;
    private final DocumentStateService stateService;
    private final OrchestrationEventPublisher eventPublisher;

    public DocumentService(FileStorageService fileStorage,
                            DocumentRepository documentRepo,
                            TenantRepository tenantRepo,
                            DocumentStateService stateService,
                            OrchestrationEventPublisher eventPublisher) {
        this.fileStorage = fileStorage;
        this.documentRepo = documentRepo;
        this.tenantRepo = tenantRepo;
        this.stateService = stateService;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Upload a document: store file, create DB records, trigger orchestrator.
     */
    @Transactional
    public DocumentProcessingState uploadDocument(MultipartFile file) throws IOException {
        UUID tenantId = TenantContext.requireCurrentTenant();
        Tenant tenant = tenantRepo.findById(tenantId)
                .orElseThrow(() -> new IllegalStateException("Tenant not found: " + tenantId));

        // Create document record first to get the UUID
        Document doc = Document.builder()
                .tenant(tenant)
                .docType("UNKNOWN")
                .originalFilename(file.getOriginalFilename())
                .fileSize(file.getSize())
                .contentType(file.getContentType())
                .build();
        doc = documentRepo.save(doc);

        // Store file using B2 or local, with correct path pattern
        String storagePath = fileStorage.storeOriginal(file, tenantId, doc.getId());
        doc.setStoragePath(storagePath);
        doc = documentRepo.save(doc);

        // Create processing state (One-Table Orchestrator)
        DocumentProcessingState state = stateService.createInitialState(
                tenantId, doc.getId(), storagePath);

        // Publish first step to RabbitMQ
        eventPublisher.publishNextStep(state.getId(), ProcessingStep.OCR);

        log.info("Document uploaded: {} → state {} → OCR queue", doc.getId(), state.getId());
        return state;
    }

    /**
     * Get all documents with their processing state for the current tenant.
     */
    public List<DocumentStatusDto> getDocumentsWithStatus() {
        UUID tenantId = TenantContext.requireCurrentTenant();
        List<Document> docs = documentRepo.findByTenantIdOrderByCreatedAtDesc(tenantId);

        return docs.stream().map(doc -> {
            var state = stateService.findByDocumentId(doc.getId()).orElse(null);
            return new DocumentStatusDto(
                    state != null ? state.getId() : null,
                    doc.getId(),
                    doc.getOriginalFilename(),
                    doc.getDocType(),
                    state != null ? state.getCurrentStep() : null,
                    state != null ? state.getStatus() : null,
                    state != null ? state.getConfidenceScore() : null,
                    state != null ? state.getRetryCount() : null,
                    state != null ? state.getErrorMessage() : null,
                    state != null ? state.getStartedAt() : null,
                    state != null ? state.getUpdatedAt() : null,
                    state != null ? state.getCompletedAt() : null
            );
        }).collect(Collectors.toList());
    }
}
