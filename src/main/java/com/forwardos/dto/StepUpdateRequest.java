package com.forwardos.dto;

import com.forwardos.domain.enums.ProcessingStep;

public record StepUpdateRequest(
    Long stateId,
    ProcessingStep nextStep,
    String extractedData,
    Double confidenceScore,
    String errorMessage
) {}
