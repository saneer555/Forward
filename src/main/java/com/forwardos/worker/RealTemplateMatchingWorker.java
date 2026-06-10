package com.forwardos.worker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.domain.Template;
import com.forwardos.domain.enums.ProcessingStep;
import com.forwardos.orchestrator.DocumentStateService;
import com.forwardos.orchestrator.OrchestrationEventPublisher;
import com.forwardos.repository.TemplateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Real template matching worker — selects JasperReports template based on trade lane,
 * carrier and document type from the extracted data.
 */
@Component
public class RealTemplateMatchingWorker {

    private static final Logger log = LoggerFactory.getLogger(RealTemplateMatchingWorker.class);

    private final DocumentStateService stateService;
    private final OrchestrationEventPublisher eventPublisher;
    private final TemplateRepository templateRepository;
    private final ObjectMapper objectMapper;

    public RealTemplateMatchingWorker(DocumentStateService stateService,
                                       OrchestrationEventPublisher eventPublisher,
                                       TemplateRepository templateRepository,
                                       ObjectMapper objectMapper) {
        this.stateService = stateService;
        this.eventPublisher = eventPublisher;
        this.templateRepository = templateRepository;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = "forwardos.template-matching")
    public void processTemplateMatching(String stateIdStr) {
        Long stateId = Long.parseLong(stateIdStr);
        long startMs = System.currentTimeMillis();
        log.info("[TEMPLATE] Processing state={}", stateId);

        try {
            DocumentProcessingState state = stateService.findById(stateId)
                    .orElseThrow(() -> new IllegalArgumentException("State not found: " + stateId));

            String extractedJson = state.getExtractedData();
            String docType = "BILL_OF_LADING";
            String portOfLoading = "";
            String portOfDischarge = "";
            String lane = "GLOBAL";
            String carrier = "GENERIC";
            String matchedTemplateId = null;

            try {
                JsonNode node = objectMapper.readTree(extractedJson);
                portOfLoading = node.path("port_of_loading").asText("").toUpperCase();
                portOfDischarge = node.path("port_of_discharge").asText("").toUpperCase();
                docType = detectDocType(node);
                lane = detectLane(portOfLoading, portOfDischarge);
                carrier = node.path("carrier").asText("GENERIC").toUpperCase();
            } catch (Exception e) {
                log.warn("[TEMPLATE] state={} could not parse extracted_data: {}", stateId, e.getMessage());
            }

            // 1. Try tenant-specific template
            Optional<Template> matched = templateRepository.findFirstByTenantIdAndLaneAndCarrierAndDocType(
                    state.getTenantId(), lane, carrier, docType);

            // 2. Fall back to global template with same lane/carrier/docType
            if (matched.isEmpty()) {
                matched = templateRepository.findFirstByIsGlobalTrueAndLaneAndCarrierAndDocType(lane, carrier, docType);
            }

            // 3. Fall back to global template with just docType
            if (matched.isEmpty()) {
                matched = templateRepository.findFirstByIsGlobalTrueAndDocType(docType);
            }

            // 4. Use system default
            if (matched.isEmpty()) {
                matched = templateRepository.findFirstByIsGlobalTrueAndJasperTemplateStartingWith("DEFAULT_");
            }

            if (matched.isPresent()) {
                Template t = matched.get();
                matchedTemplateId = t.getId().toString();
                log.info("[TEMPLATE] state={} matched template='{}' lane='{}' carrier='{}'",
                        stateId, t.getName(), t.getLane(), t.getCarrier());
            } else {
                log.warn("[TEMPLATE] state={} no template found, using BUILTIN default", stateId);
                matchedTemplateId = "BUILTIN_DEFAULT";
            }

            // Embed matched template ID in extracted_data
            String updatedData = embedTemplateId(extractedJson, matchedTemplateId, docType);

            stateService.advanceStep(stateId, ProcessingStep.DOCUMENT_GENERATION, updatedData, null);
            eventPublisher.publishNextStep(stateId, ProcessingStep.DOCUMENT_GENERATION);

            long durationMs = System.currentTimeMillis() - startMs;
            log.info("[TEMPLATE] state={} completed in {}ms templateId={}", stateId, durationMs, matchedTemplateId);

        } catch (Exception e) {
            log.error("[TEMPLATE] state={} failed: {}", stateId, e.getMessage(), e);
            stateService.failStep(stateId, "Template matching failed: " + e.getMessage());
        }
    }

    private String detectDocType(JsonNode node) {
        if (!node.path("bill_of_lading_no").asText("").isBlank()) return "BILL_OF_LADING";
        if (!node.path("invoice_no").asText("").isBlank()) return "COMMERCIAL_INVOICE";
        if (!node.path("description").asText("").isBlank()) return "PACKING_LIST";
        return "BILL_OF_LADING"; // Default
    }

    private String detectLane(String loading, String discharge) {
        boolean asiaLoading = loading.contains("CHINA") || loading.contains("SHANGHAI")
                || loading.contains("HONG KONG") || loading.contains("JAPAN")
                || loading.contains("KOREA") || loading.contains("SINGAPORE");
        boolean americasDischarge = discharge.contains("US") || discharge.contains("UNITED STATES")
                || discharge.contains("LOS ANGELES") || discharge.contains("NEW YORK")
                || discharge.contains("HOUSTON");
        boolean europeLoading = loading.contains("EUROPE") || loading.contains("GERMANY")
                || loading.contains("UK") || loading.contains("NETHERLANDS")
                || loading.contains("ROTTERDAM");

        if (asiaLoading && americasDischarge) return "ASIA_AMERICAS";
        if (europeLoading && americasDischarge) return "EUROPE_AMERICAS";
        return "GLOBAL";
    }

    private String embedTemplateId(String json, String templateId, String docType) {
        try {
            ObjectNode node = (ObjectNode) objectMapper.readTree(json);
            node.put("_matched_template_id", templateId);
            node.put("_doc_type", docType);
            return objectMapper.writeValueAsString(node);
        } catch (Exception e) {
            log.warn("[TEMPLATE] Could not embed template ID into extracted_data: {}", e.getMessage());
            return json;
        }
    }
}
