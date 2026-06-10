package com.forwardos.billing;

import com.stripe.Stripe;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StripeConfig {
    private static final Logger log = LoggerFactory.getLogger(StripeConfig.class);

    @Value("${STRIPE_SECRET_KEY:}")
    private String secretKey;

    @PostConstruct
    public void init() {
        if (secretKey != null && !secretKey.isBlank()) {
            Stripe.apiKey = secretKey;
            log.info("Stripe configured");
        } else {
            log.warn("STRIPE_SECRET_KEY not set — Stripe features disabled");
        }
    }
}
