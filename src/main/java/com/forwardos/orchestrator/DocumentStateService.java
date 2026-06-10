package com.forwardos.orchestrator;

import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.domain.enums.ProcessingStatus;
import com.forwardos.domain.enums.ProcessingStep;
import com.forwardos.repository.DocumentProcessingStateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * CRUD operations on the One-Table Orchestrator (document_processing_state).
 * All writes use optimistic locking via @Version to prevent concurrent worker corruption.
 */
@Service
public class DocumentStateService {

    private static final Logger log = LoggerFactory.getLogger(DocumentStateService.class);
    private static final int MAX_RETRIES = 2;

    private final DocumentProcessingStateRepository stateRepo;
    private final StepTransitionService transitionService;

    public DocumentStateService(DocumentProcessingStateRepository stateRepo,
                                 StepTransitionService transitionService) {
        this.stateRepo = stateRepo;
        this.transitionService = transitionService;
    }

    /**
     * Create initial processing state for a newly uploaded document.
     */
    @Transactional
    public DocumentProcessingState createInitialState(UUID tenantId, UUID documentId, String fileUrl) {
        DocumentProcessingState state = DocumentProcessingState.builder()
                .tenantId(tenantId)
                .documentId(documentId)
                .currentStep(ProcessingStep.UPLOADED)
                .status(ProcessingStatus.PROCESSING)
                .originalFileUrl(fileUrl)
                .build();

        DocumentProcessingState saved = stateRepo.save(state);
        log.info("Created processing state {} for document {}", saved.getId(), documentId);
        return saved;
    }

    /**
     * Advance to the next step in the pipeline.
     * Uses optimistic locking — will throw ObjectOptimisticLockingFailureException on conflict.
     */
    @Transactional
    public DocumentProcessingState advanceStep(Long stateId, ProcessingStep nextStep,
                                                String extractedData, BigDecimal confidenceScore) {
        DocumentProcessingState state = stateRepo.findById(stateId)
                .orElseThrow(() -> new IllegalArgumentException("State not found: " + stateId));

        ProcessingStep oldStep = state.getCurrentStep();
        transitionService.validateTransition(oldStep, nextStep);

        state.setCurrentStep(nextStep);
        if (extractedData != null) {
            state.setExtractedData(extractedData);
        }
        if (confidenceScore != null) {
            state.setConfidenceScore(confidenceScore);
        }

        if (nextStep == ProcessingStep.COMPLETED) {
            state.setStatus(ProcessingStatus.COMPLETED);
            state.setCompletedAt(Instant.now());
        }

        try {
            DocumentProcessingState saved = stateRepo.save(state);
            long durationMs = Instant.now().toEpochMilli() - state.getUpdatedAt().toEpochMilli();
            log.info("State {} advanced: {} → {} (duration: {}ms)", stateId, oldStep, nextStep, durationMs);
            return saved;
        } catch (ObjectOptimisticLockingFailureException e) {
            log.warn("Optimistic lock conflict on state {}. Another worker updated it.", stateId);
            throw e;
        }
    }

    /**
     * Mark a step as failed. If under max retries, keep status as PROCESSING.
     * If max retries exceeded, mark as FAILED.
     */
    @Transactional
    public DocumentProcessingState failStep(Long stateId, String errorMessage) {
        DocumentProcessingState state = stateRepo.findById(stateId)
                .orElseThrow(() -> new IllegalArgumentException("State not found: " + stateId));

        state.setRetryCount(state.getRetryCount() + 1);
        state.setLastErrorStep(state.getCurrentStep().name());
        state.setErrorMessage(errorMessage);

        if (state.getRetryCount() >= MAX_RETRIES) {
            state.setCurrentStep(ProcessingStep.FAILED);
            state.setStatus(ProcessingStatus.FAILED);
            log.error("State {} FAILED after {} retries at step {}",
                    stateId, state.getRetryCount(), state.getLastErrorStep());
        } else {
            log.warn("State {} retry {}/{} at step {}",
                    stateId, state.getRetryCount(), MAX_RETRIES, state.getCurrentStep());
        }

        return stateRepo.save(state);
    }

    /**
     * Mark for human review (confidence below threshold).
     */
    @Transactional
    public DocumentProcessingState markForReview(Long stateId) {
        DocumentProcessingState state = stateRepo.findById(stateId)
                .orElseThrow(() -> new IllegalArgumentException("State not found: " + stateId));
        state.setStatus(ProcessingStatus.NEEDS_REVIEW);
        return stateRepo.save(state);
    }

    public Optional<DocumentProcessingState> findByDocumentId(UUID documentId) {
        return stateRepo.findByDocumentId(documentId);
    }

    public Optional<DocumentProcessingState> findById(Long stateId) {
        return stateRepo.findById(stateId);
    }

    public List<DocumentProcessingState> findByTenantId(UUID tenantId) {
        return stateRepo.findByTenantIdOrderByStartedAtDesc(tenantId);
    }
}
