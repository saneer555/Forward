package com.forwardos.controller;

import com.forwardos.domain.Tenant;
import com.forwardos.domain.User;
import com.forwardos.domain.enums.TenantTier;
import com.forwardos.domain.enums.UserRole;
import com.forwardos.repository.TenantRepository;
import com.forwardos.repository.UserRepository;
import com.forwardos.security.TenantContext;
import com.forwardos.tier.TierLimitException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserManagementController {

    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final PasswordEncoder passwordEncoder;

    public UserManagementController(UserRepository userRepository,
                                    TenantRepository tenantRepository,
                                    PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.tenantRepository = tenantRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping
    public ResponseEntity<List<User>> getUsers() {
        return ResponseEntity.ok(userRepository.findAll()); // Isolation enforced via RLS / Interceptor
    }

    @PostMapping
    public ResponseEntity<User> createUser(@RequestBody UserRequest request) {
        UUID tenantId = TenantContext.requireCurrentTenant();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalStateException("Tenant not found"));

        long userCount = userRepository.count();
        if (tenant.getTier() == TenantTier.STARTER && userCount >= 2) {
            throw new TierLimitException("Starter tier is limited to 2 users.");
        }
        if (tenant.getTier() == TenantTier.GROWTH && userCount >= 8) {
            throw new TierLimitException("Growth tier is limited to 8 users.");
        }

        User user = User.builder()
                .tenant(tenant)
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(request.role() != null ? request.role() : UserRole.OPERATOR)
                .firstName(request.firstName())
                .lastName(request.lastName())
                .build();

        return ResponseEntity.ok(userRepository.save(user));
    }

    public record UserRequest(
            String email,
            String password,
            UserRole role,
            String firstName,
            String lastName
    ) {}
}
