package com.forwardos.dto;

import java.util.UUID;

public record LoginResponse(
    String token,
    UUID userId,
    UUID tenantId,
    String email,
    String role,
    String tenantName
) {}
