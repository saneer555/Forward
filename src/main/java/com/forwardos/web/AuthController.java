package com.forwardos.web;

import com.forwardos.domain.User;
import com.forwardos.dto.LoginRequest;
import com.forwardos.dto.LoginResponse;
import com.forwardos.repository.UserRepository;
import com.forwardos.security.JwtTokenProvider;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final UserRepository userRepo;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordEncoder passwordEncoder;
    private final com.forwardos.config.LocalModeService localModeService;

    public AuthController(UserRepository userRepo,
                           JwtTokenProvider jwtTokenProvider,
                           PasswordEncoder passwordEncoder,
                           com.forwardos.config.LocalModeService localModeService) {
        this.userRepo = userRepo;
        this.jwtTokenProvider = jwtTokenProvider;
        this.passwordEncoder = passwordEncoder;
        this.localModeService = localModeService;
    }

    /**
     * REST API login — returns JWT token + sets cookie.
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody @Valid LoginRequest request,
                                   HttpServletRequest httpRequest,
                                   HttpServletResponse response) {
        // Server-side local mode: accept demo credentials without DB lookup
        if (localModeService.isLocalMode()) {
            String demoEmail = "demo@gebmaat.local";
            String demoPass = "password";
            if (demoEmail.equals(request.email()) && demoPass.equals(request.password())) {
                java.util.UUID userId = java.util.UUID.randomUUID();
                java.util.UUID tenantId = java.util.UUID.randomUUID();
                String token = jwtTokenProvider.generateToken(userId, tenantId, request.email(), "ADMIN");
                Cookie cookie = new Cookie("jwt_token", token);
                cookie.setHttpOnly(true);
                cookie.setPath("/");
                cookie.setMaxAge(86400);
                response.addCookie(cookie);
                return ResponseEntity.ok(new LoginResponse(token, userId, tenantId, request.email(), "ADMIN", "gebmaat (local)"));
            } else {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid email or password"));
            }
        }

        User user = userRepo.findByEmail(request.email()).orElse(null);

        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            String clientIp = httpRequest.getRemoteAddr();
            String forwardedFor = httpRequest.getHeader("X-Forwarded-For");
            if (forwardedFor != null && !forwardedFor.isEmpty()) {
                clientIp = forwardedFor.split(",")[0];
            }
            log.warn("Authentication failed for email: {} from IP: {}", request.email(), clientIp);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid email or password"));
        }

        String token = jwtTokenProvider.generateToken(
                user.getId(),
                user.getTenant().getId(),
                user.getEmail(),
                user.getRole().name()
        );

        // Set JWT as HttpOnly cookie for React app
        Cookie cookie = new Cookie("jwt_token", token);
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(86400); // 24 hours
        response.addCookie(cookie);

        return ResponseEntity.ok(new LoginResponse(
                token,
                user.getId(),
                user.getTenant().getId(),
                user.getEmail(),
                user.getRole().name(),
                user.getTenant().getName()
        ));
    }

    /**
     * Logout — clear JWT cookie.
     */
    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(HttpServletResponse response) {
        Cookie cookie = new Cookie("jwt_token", "");
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }
}
