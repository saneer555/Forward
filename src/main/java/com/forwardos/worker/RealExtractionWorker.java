package com.forwardos.worker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.forwardos.ai.OpenAiClient;
import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.domain.enums.ProcessingStep;
import com.forwardos.orchestrator.DocumentStateService;
import com.forwardos.orchestrator.OrchestrationEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.List;

/**
 * Real AI extraction worker — uses GPT-4o mini to extract structured freight fields from OCR text.
 */
@Component
public class RealExtractionWorker {

    private static final Logger log = LoggerFactory.getLogger(RealExtractionWorker.class);

    private static final List<String> FREIGHT_FIELDS = Arrays.asList(
            "shipper", "consignee", "notify_party", "vessel", "voyage",
            "port_of_loading", "port_of_discharge", "bill_of_lading_no",
            "container_no", "description", "gross_weight_kg", "measurement_cbm",
            "hs_code", "invoice_no", "invoice_date", "total_value", "currency"
    );

    private final DocumentStateService stateService;
    private final OrchestrationEventPublisher eventPublisher;
    private final OpenAiClient openAiClient;
    private final ObjectMapper objectMapper;
    private final String extractionModel;

    public RealExtractionWorker(DocumentStateService stateService,
                                  OrchestrationEventPublisher eventPublisher,
                                  OpenAiClient openAiClient,
                                  ObjectMapper objectMapper,
                                  @Value("${OPENAI_EXTRACTION_MODEL:gpt-4o-mini}") String extractionModel) {
        this.stateService = stateService;
        this.eventPublisher = eventPublisher;
        this.openAiClient = openAiClient;
        this.objectMapper = objectMapper;
        this.extractionModel = extractionModel;
    }

    @RabbitListener(queues = "forwardos.extraction")
    public void processExtraction(String stateIdStr) {
        Long stateId = Long.parseLong(stateIdStr);
        long startMs = System.currentTimeMillis();
        log.info("[EXTRACTION] Processing state={}", stateId);

        try {
            DocumentProcessingState state = stateService.findById(stateId)
                    .orElseThrow(() -> new IllegalArgumentException("State not found: " + stateId));

            String rawText = state.getExtractedData();
            if (rawText == null || rawText.isBlank() || rawText.equals("{}")) {
                stateService.failStep(stateId, "No OCR text found for extraction");
                return;
            }

            // Call GPT-4o mini with 429 retry
            String jsonResponse = callWithRetry(rawText);

            // Compute confidence score
            BigDecimal confidence = computeConfidence(jsonResponse);

            log.info("[EXTRACTION] state={} confidence={}%", stateId, confidence);

            // Mark for review if confidence < 70
            if (confidence.compareTo(new BigDecimal("70.00")) < 0) {
                stateService.markForReview(stateId);
                log.warn("[EXTRACTION] state={} NEEDS_REVIEW (confidence={})", stateId, confidence);
            }

            // Advance to TEMPLATE_MATCHING
            stateService.advanceStep(stateId, ProcessingStep.TEMPLATE_MATCHING, jsonResponse, confidence);
            eventPublisher.publishNextStep(stateId, ProcessingStep.TEMPLATE_MATCHING);

            long durationMs = System.currentTimeMillis() - startMs;
            log.info("[EXTRACTION] state={} completed in {}ms confidence={}", stateId, durationMs, confidence);

        } catch (OpenAiClient.RateLimitException e) {
            log.warn("[EXTRACTION] state={} rate limit (already retried)", stateId);
            stateService.failStep(stateId, "Extraction rate limit: " + e.getMessage());
        } catch (Exception e) {
            log.error("[EXTRACTION] state={} failed: {}", stateId, e.getMessage(), e);
            stateService.failStep(stateId, "Extraction failed: " + e.getMessage());
        }
    }

    private String callWithRetry(String rawText) throws Exception {
        try {
            return openAiClient.extractFreightFields(rawText, extractionModel);
        } catch (OpenAiClient.RateLimitException e) {
            log.warn("[EXTRACTION] Rate limited, retrying after 2 seconds...");
            Thread.sleep(2000);
            return openAiClient.extractFreightFields(rawText, extractionModel);
        }
    }

    private BigDecimal computeConfidence(String jsonResponse) {
        try {
            JsonNode node = objectMapper.readTree(jsonResponse);
            long nonNull = FREIGHT_FIELDS.stream()
                    .filter(f -> !node.path(f).isNull()
                            && !node.path(f).isMissingNode()
                            && !node.path(f).asText("").isBlank())
                    .count();
            double score = (double) nonNull / FREIGHT_FIELDS.size() * 100.0;
            return BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP);
        } catch (Exception e) {
            log.warn("[EXTRACTION] Failed to compute confidence: {}", e.getMessage());
            return BigDecimal.ZERO;
        }
    }
}
