package com.forwardos.orchestrator;

import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.domain.enums.ProcessingStep;
import com.forwardos.dto.DocumentStatusDto;
import com.forwardos.security.TenantContext;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST API for the One-Table Orchestrator.
 * Endpoints from blueprint §2.5.
 */
@RestController
@RequestMapping("/api/orchestrator")
public class OrchestratorController {

    private final DocumentStateService stateService;
    private final OrchestrationEventPublisher eventPublisher;

    public OrchestratorController(DocumentStateService stateService,
                                   OrchestrationEventPublisher eventPublisher) {
        this.stateService = stateService;
        this.eventPublisher = eventPublisher;
    }

    /**
     * GET /api/orchestrator/state/{documentId} — Get current state of a document.
     */
    @GetMapping("/state/{documentId}")
    public ResponseEntity<DocumentProcessingState> getState(@PathVariable UUID documentId) {
        return stateService.findByDocumentId(documentId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /api/orchestrator/states — List all states for current tenant.
     */
    @GetMapping("/states")
    public ResponseEntity<List<DocumentProcessingState>> listStates() {
        UUID tenantId = TenantContext.requireCurrentTenant();
        return ResponseEntity.ok(stateService.findByTenantId(tenantId));
    }

    /**
     * POST /api/orchestrator/retry — Trigger manual retry for a failed document.
     */
    @PostMapping("/retry/{stateId}")
    public ResponseEntity<DocumentProcessingState> retry(@PathVariable Long stateId) {
        DocumentProcessingState state = stateService.findById(stateId)
                .orElseThrow(() -> new IllegalArgumentException("State not found: " + stateId));

        if (state.getCurrentStep() != ProcessingStep.FAILED) {
            return ResponseEntity.badRequest().build();
        }

        // Reset to UPLOADED and re-publish
        var reset = stateService.advanceStep(stateId, ProcessingStep.UPLOADED, null, null);
        eventPublisher.publishNextStep(reset.getId(), ProcessingStep.OCR);
        return ResponseEntity.ok(reset);
    }
}
