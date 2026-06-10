package com.forwardos.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Validates that all mandatory production secrets are present at application startup.
 * If any required environment variable is missing the application will fail to start
 * immediately, providing a clear error message rather than failing at runtime.
 *
 * <p>Note: the {@code @Value} placeholders below have NO default values intentionally.
 * Spring will throw a {@code BeanCreationException} before {@code @PostConstruct} even
 * fires if an unresolvable placeholder is encountered — this is an additional safety net
 * that performs a human-readable check with all missing vars reported at once.
 */
@Component
@Profile("prod")
public class ProductionSecretValidator {

    private static final Logger log = LoggerFactory.getLogger(ProductionSecretValidator.class);

    // All required secrets — NO defaults. Spring itself will refuse to start if any
    // of these environment variables are absent (placeholder resolution failure).
    @Value("${JWT_SECRET}")
    private String jwtSecret;

    @Value("${SUPABASE_DB_URL}")
    private String dbUrl;

    @Value("${SUPABASE_DB_USER}")
    private String dbUser;

    @Value("${SUPABASE_DB_PASSWORD}")
    private String dbPassword;

    @Value("${RABBITMQ_HOST}")
    private String rabbitmqHost;

    @Value("${RABBITMQ_USER}")
    private String rabbitmqUser;

    @Value("${RABBITMQ_PASS}")
    private String rabbitmqPass;

    @Value("${OPENAI_API_KEY}")
    private String openAiApiKey;

    @Value("${BACKBLAZE_KEY_ID}")
    private String b2KeyId;

    @Value("${BACKBLAZE_APP_KEY}")
    private String b2AppKey;

    @Value("${BACKBLAZE_BUCKET}")
    private String b2Bucket;

    @Value("${STRIPE_SECRET_KEY}")
    private String stripeSecretKey;

    @Value("${STRIPE_WEBHOOK_SECRET}")
    private String stripeWebhookSecret;

    @Value("${INBOX_ENCRYPTION_KEY}")
    private String inboxEncryptionKey;

    @Value("${FRONTEND_URL}")
    private String frontendUrl;

    @PostConstruct
    public void validateSecrets() {
        List<String> missing = new ArrayList<>();

        if (isBlank(jwtSecret))              missing.add("JWT_SECRET");
        if (isBlank(dbUrl))                  missing.add("SUPABASE_DB_URL");
        if (isBlank(dbUser))                 missing.add("SUPABASE_DB_USER");
        if (isBlank(dbPassword))             missing.add("SUPABASE_DB_PASSWORD");
        if (isBlank(rabbitmqHost))           missing.add("RABBITMQ_HOST");
        if (isBlank(rabbitmqUser))           missing.add("RABBITMQ_USER");
        if (isBlank(rabbitmqPass))           missing.add("RABBITMQ_PASS");
        if (isBlank(openAiApiKey))           missing.add("OPENAI_API_KEY");
        if (isBlank(b2KeyId))               missing.add("BACKBLAZE_KEY_ID");
        if (isBlank(b2AppKey))              missing.add("BACKBLAZE_APP_KEY");
        if (isBlank(b2Bucket))              missing.add("BACKBLAZE_BUCKET");
        if (isBlank(stripeSecretKey))        missing.add("STRIPE_SECRET_KEY");
        if (isBlank(stripeWebhookSecret))    missing.add("STRIPE_WEBHOOK_SECRET");
        if (isBlank(inboxEncryptionKey))     missing.add("INBOX_ENCRYPTION_KEY");
        if (isBlank(frontendUrl))            missing.add("FRONTEND_URL");

        // Additional semantic checks
        if (!isBlank(jwtSecret) && jwtSecret.length() < 32) {
            missing.add("JWT_SECRET (must be at least 32 characters)");
        }
        if (!isBlank(inboxEncryptionKey) && inboxEncryptionKey.length() < 32) {
            missing.add("INBOX_ENCRYPTION_KEY (must be at least 32 characters for AES-256)");
        }

        if (!missing.isEmpty()) {
            String errorMsg = String.format(
                "%n[ForwardOS] PRODUCTION STARTUP FAILURE — Missing or invalid required environment variables:%n  - %s%n" +
                "Set all required variables before starting the application in prod profile.",
                String.join("%n  - ", missing)
            );
            log.error(errorMsg);
            throw new IllegalStateException(
                "Production startup failed: missing required environment variables: " + missing
            );
        }

        log.info("[ForwardOS] All required production secrets validated successfully.");
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
