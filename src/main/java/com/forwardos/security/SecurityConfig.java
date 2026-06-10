package com.forwardos.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.security.web.header.writers.XXssProtectionHeaderWriter;

import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;

import java.util.Arrays;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final Environment environment;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                          Environment environment) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.environment = environment;
    }

    private boolean isProdProfile() {
        return Arrays.asList(environment.getActiveProfiles()).contains("prod");
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(org.springframework.security.config.Customizer.withDefaults())
            .csrf(csrf -> csrf.disable()) // JWT-based, no CSRF needed
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Public endpoints
                .requestMatchers("/login", "/api/auth/login", "/api/admin/**").permitAll()
                .requestMatchers("/s/**").permitAll()  // Share links
                .requestMatchers("/h2-console/**").permitAll()  // Dev only
                .requestMatchers("/css/**", "/js/**", "/images/**", "/favicon.ico").permitAll()
                .requestMatchers("/error").permitAll()
                .requestMatchers("/api/billing/webhook").permitAll()  // Stripe webhooks
                .requestMatchers("/actuator/health").permitAll()  // Health check
                // Restrict sensitive actuator endpoints to admins
                .requestMatchers("/actuator/metrics", "/actuator/env", "/actuator/loggers")
                    .hasRole("ADMIN")
                // Everything else requires authentication
                .anyRequest().authenticated()
            )
            .headers(headers -> {
                if (isProdProfile()) {
                    // Production: strict security headers
                    headers
                        // HSTS: 1 year, include subdomains, preload-ready
                        .httpStrictTransportSecurity(hsts -> hsts
                            .includeSubDomains(true)
                            .maxAgeInSeconds(31536000)
                            .preload(true)
                        )
                        // Prevent MIME-type sniffing
                        .contentTypeOptions(org.springframework.security.config.Customizer.withDefaults())
                        // Block clickjacking
                        .frameOptions(frame -> frame.deny())
                        // XSS protection (legacy browsers)
                        .xssProtection(xss -> xss
                            .headerValue(XXssProtectionHeaderWriter.HeaderValue.ENABLED_MODE_BLOCK)
                        )
                        // Restrict referrer info
                        .referrerPolicy(referrer -> referrer
                            .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)
                        )
                        // Content Security Policy
                        .contentSecurityPolicy(csp -> csp
                            .policyDirectives(
                                "default-src 'self'; " +
                                "script-src 'self'; " +
                                "style-src 'self' 'unsafe-inline'; " +
                                "img-src 'self' data:; " +
                                "font-src 'self'; " +
                                "connect-src 'self'; " +
                                "frame-ancestors 'none'; " +
                                "base-uri 'self'; " +
                                "form-action 'self'"
                            )
                        )
                        // Permissions policy (formerly Feature-Policy)
                        .addHeaderWriter(new StaticHeadersWriter(
                            "Permissions-Policy",
                            "camera=(), microphone=(), geolocation=(), payment=()"
                        ));
                } else {
                    // Dev: allow H2 console in frame, no HSTS
                    headers.frameOptions(frame -> frame.sameOrigin());
                }
            })
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public RoleHierarchy roleHierarchy() {
        RoleHierarchyImpl roleHierarchy = new RoleHierarchyImpl();
        String hierarchy = "ROLE_ADMIN > ROLE_OPERATOR \n ROLE_OPERATOR > ROLE_REVIEWER \n ROLE_REVIEWER > ROLE_VIEWER";
        roleHierarchy.setHierarchy(hierarchy);
        return roleHierarchy;
    }
}
