package com.forwardos.dto;

import com.forwardos.domain.enums.ProcessingStatus;
import com.forwardos.domain.enums.ProcessingStep;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record DocumentStatusDto(
    Long stateId,
    UUID documentId,
    String originalFilename,
    String docType,
    ProcessingStep currentStep,
    ProcessingStatus status,
    BigDecimal confidenceScore,
    Integer retryCount,
    String errorMessage,
    Instant startedAt,
    Instant updatedAt,
    Instant completedAt
) {}
