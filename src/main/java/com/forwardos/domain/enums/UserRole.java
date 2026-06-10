package com.forwardos.domain.enums;

/**
 * User roles with tiered access.
 * Starter: ADMIN + OPERATOR
 * Growth:  + REVIEWER + VIEWER
 * Enterprise: Custom roles (future)
 */
public enum UserRole {
    ADMIN,
    OPERATOR,
    REVIEWER,
    VIEWER
}
