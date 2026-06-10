package com.forwardos.billing;

import com.forwardos.domain.AuditLog;
import com.forwardos.domain.Tenant;
import com.forwardos.domain.enums.TenantTier;
import com.forwardos.repository.AuditLogRepository;
import com.forwardos.repository.TenantRepository;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.*;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.forwardos.security.TenantContext;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/billing")
public class StripeWebhookController {

    private static final Logger log = LoggerFactory.getLogger(StripeWebhookController.class);

    private final TenantRepository tenantRepo;
    private final AuditLogRepository auditLogRepo;

    @Value("${STRIPE_WEBHOOK_SECRET:}")
    private String webhookSecret;

    @Value("${STRIPE_STARTER_PRICE_ID:price_starter}")
    private String starterPriceId;

    @Value("${STRIPE_GROWTH_PRICE_ID:price_growth}")
    private String growthPriceId;

    @Value("${STRIPE_ENTERPRISE_PRICE_ID:price_enterprise}")
    private String enterprisePriceId;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    public StripeWebhookController(TenantRepository tenantRepo, AuditLogRepository auditLogRepo) {
        this.tenantRepo = tenantRepo;
        this.auditLogRepo = auditLogRepo;
    }

    @GetMapping("/current-plan")
    public ResponseEntity<Map<String, Object>> getCurrentPlan() {
        UUID tenantId = TenantContext.requireCurrentTenant();
        Tenant tenant = tenantRepo.findById(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Tenant not found"));

        return ResponseEntity.ok(Map.of(
            "tier", tenant.getTier().name(),
            "stripeCustomerId", tenant.getStripeCustomerId() != null ? tenant.getStripeCustomerId() : "",
            "stripeSubscriptionId", tenant.getStripeSubscriptionId() != null ? tenant.getStripeSubscriptionId() : ""
        ));
    }

    @PostMapping(value = "/webhook", consumes = "application/json")
    public ResponseEntity<String> handleWebhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader) {

        if (webhookSecret.isBlank()) {
            log.warn("STRIPE_WEBHOOK_SECRET not configured — skipping signature verification");
            return ResponseEntity.ok("ignored");
        }

        Event event;
        try {
            event = Webhook.constructEvent(payload, sigHeader, webhookSecret);
        } catch (SignatureVerificationException e) {
            log.warn("Stripe webhook signature verification failed: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid signature");
        }

        log.info("Received Stripe event: {}", event.getType());

        switch (event.getType()) {
            case "customer.subscription.created", "customer.subscription.updated" -> {
                event.getDataObjectDeserializer().getObject().ifPresent(obj -> {
                    if (obj instanceof Subscription sub) {
                        updateTenantTier(sub);
                    }
                });
            }
            case "customer.subscription.deleted" -> {
                event.getDataObjectDeserializer().getObject().ifPresent(obj -> {
                    if (obj instanceof Subscription sub) {
                        downgradeToStarter(sub, "subscription_deleted");
                    }
                });
            }
            case "invoice.payment_failed" -> {
                event.getDataObjectDeserializer().getObject().ifPresent(obj -> {
                    if (obj instanceof Invoice invoice) {
                        String customerId = invoice.getCustomer();
                        tenantRepo.findByStripeCustomerId(customerId).ifPresent(tenant -> {
                            downgradeToStarterByTenant(tenant, "payment_failed");
                        });
                    }
                });
            }
            default -> log.debug("Unhandled Stripe event: {}", event.getType());
        }

        return ResponseEntity.ok("received");
    }

    @PostMapping("/create-checkout-session")
    public ResponseEntity<Map<String, String>> createCheckoutSession(
            @RequestBody Map<String, String> req) {
        String priceId = req.getOrDefault("priceId", growthPriceId);
        UUID tenantId = TenantContext.requireCurrentTenant();
        Tenant tenant = tenantRepo.findById(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Tenant not found"));

        try {
            SessionCreateParams params = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.SUBSCRIPTION)
                    .addLineItem(SessionCreateParams.LineItem.builder()
                            .setPrice(priceId)
                            .setQuantity(1L)
                            .build())
                    .setSuccessUrl(frontendUrl + "/billing/success?session_id={CHECKOUT_SESSION_ID}")
                    .setCancelUrl(frontendUrl + "/billing")
                    .putMetadata("tenantId", tenantId.toString())
                    .build();

            Session session = Session.create(params);
            return ResponseEntity.ok(Map.of("url", session.getUrl()));
        } catch (Exception e) {
            log.error("Failed to create Stripe checkout session: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    private void updateTenantTier(Subscription sub) {
        String customerId = sub.getCustomer();
        String priceId = sub.getItems().getData().isEmpty() ? "" :
                sub.getItems().getData().get(0).getPrice().getId();

        TenantTier newTier = mapPriceToTier(priceId);

        tenantRepo.findByStripeCustomerId(customerId).ifPresentOrElse(tenant -> {
            tenant.setTier(newTier);
            tenant.setStripeSubscriptionId(sub.getId());
            tenantRepo.save(tenant);
            log.info("Tenant {} tier updated to {} (subscription: {})", tenant.getId(), newTier, sub.getId());
        }, () -> log.warn("No tenant found for Stripe customer: {}", customerId));
    }

    private void downgradeToStarter(Subscription sub, String reason) {
        String customerId = sub.getCustomer();
        tenantRepo.findByStripeCustomerId(customerId).ifPresent(t -> downgradeToStarterByTenant(t, reason));
    }

    private void downgradeToStarterByTenant(Tenant tenant, String reason) {
        TenantTier oldTier = tenant.getTier();
        tenant.setTier(TenantTier.STARTER);
        tenantRepo.save(tenant);
        log.warn("Tenant {} downgraded to STARTER (reason: {})", tenant.getId(), reason);

        AuditLog audit = AuditLog.builder()
                .tenantId(tenant.getId())
                .action("TIER_DOWNGRADE")
                .entityType("TENANT")
                .entityId(tenant.getId())
                .changes("{\"from\":\"" + oldTier + "\",\"to\":\"STARTER\",\"reason\":\"" + reason + "\"}")
                .createdAt(Instant.now())
                .build();
        auditLogRepo.save(audit);
    }

    private TenantTier mapPriceToTier(String priceId) {
        if (priceId.equals(enterprisePriceId)) return TenantTier.ENTERPRISE;
        if (priceId.equals(growthPriceId)) return TenantTier.GROWTH;
        return TenantTier.STARTER;
    }
}
