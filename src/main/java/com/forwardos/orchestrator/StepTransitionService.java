package com.forwardos.orchestrator;

import com.forwardos.domain.enums.ProcessingStep;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;

/**
 * Validates legal step transitions in the orchestrator state machine.
 * State machine: UPLOADED → OCR → EXTRACTION → TEMPLATE_MATCHING → DOCUMENT_GENERATION → COMPLETED
 * Any step can transition to FAILED.
 */
@Service
public class StepTransitionService {

    private static final Map<ProcessingStep, Set<ProcessingStep>> VALID_TRANSITIONS = Map.of(
        ProcessingStep.UPLOADED,             Set.of(ProcessingStep.OCR, ProcessingStep.FAILED),
        ProcessingStep.OCR,                  Set.of(ProcessingStep.EXTRACTION, ProcessingStep.FAILED),
        ProcessingStep.EXTRACTION,           Set.of(ProcessingStep.TEMPLATE_MATCHING, ProcessingStep.FAILED),
        ProcessingStep.TEMPLATE_MATCHING,    Set.of(ProcessingStep.DOCUMENT_GENERATION, ProcessingStep.FAILED),
        ProcessingStep.DOCUMENT_GENERATION,  Set.of(ProcessingStep.COMPLETED, ProcessingStep.FAILED),
        ProcessingStep.COMPLETED,            Set.of(),  // Terminal state
        ProcessingStep.FAILED,               Set.of(ProcessingStep.UPLOADED)  // Retry restarts from beginning
    );

    /**
     * Check if a transition from currentStep to nextStep is valid.
     */
    public boolean isValidTransition(ProcessingStep currentStep, ProcessingStep nextStep) {
        Set<ProcessingStep> validNextSteps = VALID_TRANSITIONS.get(currentStep);
        return validNextSteps != null && validNextSteps.contains(nextStep);
    }

    /**
     * Get the next step in the happy path.
     */
    public ProcessingStep getNextStep(ProcessingStep currentStep) {
        return switch (currentStep) {
            case UPLOADED -> ProcessingStep.OCR;
            case OCR -> ProcessingStep.EXTRACTION;
            case EXTRACTION -> ProcessingStep.TEMPLATE_MATCHING;
            case TEMPLATE_MATCHING -> ProcessingStep.DOCUMENT_GENERATION;
            case DOCUMENT_GENERATION -> ProcessingStep.COMPLETED;
            case COMPLETED, FAILED -> null; // Terminal states
        };
    }

    /**
     * Validate transition and throw if invalid.
     */
    public void validateTransition(ProcessingStep currentStep, ProcessingStep nextStep) {
        if (!isValidTransition(currentStep, nextStep)) {
            throw new IllegalStateException(
                String.format("Invalid step transition: %s → %s", currentStep, nextStep));
        }
    }
}
