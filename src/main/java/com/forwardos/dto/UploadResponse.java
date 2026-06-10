package com.forwardos.dto;

import java.util.UUID;

public record UploadResponse(
    UUID documentId,
    Long stateId,
    String filename,
    String message
) {}
