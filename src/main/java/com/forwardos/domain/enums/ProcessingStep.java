package com.forwardos.domain.enums;

/**
 * Processing steps in the One-Table Orchestrator pipeline.
 * State machine: UPLOADED → OCR → EXTRACTION → TEMPLATE_MATCHING → DOCUMENT_GENERATION → COMPLETED
 * Any step can transition to FAILED after max retries.
 */
public enum ProcessingStep {
    UPLOADED,
    OCR,
    EXTRACTION,
    TEMPLATE_MATCHING,
    DOCUMENT_GENERATION,
    COMPLETED,
    FAILED
}
