package com.forwardos.worker;

import com.forwardos.ai.OpenAiClient;
import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.domain.Tenant;
import com.forwardos.domain.enums.ProcessingStep;
import com.forwardos.domain.enums.TenantTier;
import com.forwardos.orchestrator.DocumentStateService;
import com.forwardos.orchestrator.OrchestrationEventPublisher;
import com.forwardos.repository.TenantRepository;
import com.forwardos.upload.FileStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Real OCR worker — uses GPT-4o Vision (Starter/images) or stubs to Google Document AI (Growth+/native PDF).
 */
@Component
public class RealOcrWorker {

    private static final Logger log = LoggerFactory.getLogger(RealOcrWorker.class);

    // Magic bytes for file type detection
    private static final byte[] PDF_MAGIC   = new byte[]{0x25, 0x50, 0x44, 0x46}; // %PDF
    private static final byte[] PNG_MAGIC   = new byte[]{(byte)0x89, 0x50, 0x4E, 0x47}; // PNG
    private static final byte[] JPG_MAGIC   = new byte[]{(byte)0xFF, (byte)0xD8, (byte)0xFF}; // JPEG
    private static final byte[] TIFF_MAGIC1 = new byte[]{0x49, 0x49, 0x2A, 0x00}; // TIFF LE
    private static final byte[] TIFF_MAGIC2 = new byte[]{0x4D, 0x4D, 0x00, 0x2A}; // TIFF BE

    private final DocumentStateService stateService;
    private final OrchestrationEventPublisher eventPublisher;
    private final OpenAiClient openAiClient;
    private final FileStorageService fileStorageService;
    private final TenantRepository tenantRepository;

    public RealOcrWorker(DocumentStateService stateService,
                          OrchestrationEventPublisher eventPublisher,
                          OpenAiClient openAiClient,
                          FileStorageService fileStorageService,
                          TenantRepository tenantRepository) {
        this.stateService = stateService;
        this.eventPublisher = eventPublisher;
        this.openAiClient = openAiClient;
        this.fileStorageService = fileStorageService;
        this.tenantRepository = tenantRepository;
    }

    @RabbitListener(queues = "forwardos.ocr")
    public void processOcr(String stateIdStr) {
        Long stateId = Long.parseLong(stateIdStr);
        long startMs = System.currentTimeMillis();
        log.info("[OCR] Processing state={} start", stateId);

        try {
            DocumentProcessingState state = stateService.findById(stateId)
                    .orElseThrow(() -> new IllegalArgumentException("State not found: " + stateId));

            String fileUrl = state.getOriginalFileUrl();
            if (fileUrl == null || fileUrl.isBlank()) {
                stateService.failStep(stateId, "No original_file_url found on state");
                return;
            }

            // Read file bytes
            byte[] fileBytes = fileStorageService.readBytes(fileUrl);
            log.info("[OCR] state={} tenantId={} fileSize={} bytes", stateId, state.getTenantId(), fileBytes.length);

            String mimeType = detectMimeType(fileBytes);
            boolean isImage = !mimeType.equals("application/pdf");

            // Tier-based routing: Growth/Enterprise with native PDF → stub for Google Document AI
            Tenant tenant = tenantRepository.findById(state.getTenantId()).orElse(null);
            TenantTier tier = tenant != null ? tenant.getTier() : TenantTier.STARTER;

            String rawText;
            if (!isImage && (tier == TenantTier.GROWTH || tier == TenantTier.ENTERPRISE)) {
                // Google Document AI stub — falls back to GPT-4o Vision
                log.info("[OCR] state={} tier={} → Google Document AI (stubbed, using GPT-4o)", stateId, tier);
                rawText = openAiClient.extractTextFromImage(fileBytes, "application/pdf");
            } else {
                // GPT-4o Vision for images and Starter tier
                log.info("[OCR] state={} mimeType={} → GPT-4o Vision", stateId, mimeType);
                rawText = openAiClient.extractTextFromImage(fileBytes, mimeType);
            }

            // Advance OCR step with raw text, then advance state to EXTRACTION
            stateService.advanceStep(stateId, ProcessingStep.OCR, rawText, null);
            stateService.advanceStep(stateId, ProcessingStep.EXTRACTION, null, null);
            eventPublisher.publishNextStep(stateId, ProcessingStep.EXTRACTION);

            long durationMs = System.currentTimeMillis() - startMs;
            log.info("[OCR] state={} completed in {}ms", stateId, durationMs);

        } catch (OpenAiClient.RateLimitException e) {
            log.warn("[OCR] state={} rate limited, failing step", stateId);
            stateService.failStep(stateId, "OCR rate limit: " + e.getMessage());
        } catch (Exception e) {
            log.error("[OCR] state={} failed: {}", stateId, e.getMessage(), e);
            stateService.failStep(stateId, "OCR failed: " + e.getMessage());
        }
    }

    private String detectMimeType(byte[] bytes) {
        if (bytes.length < 4) return "application/octet-stream";
        if (startsWith(bytes, PDF_MAGIC))   return "application/pdf";
        if (startsWith(bytes, PNG_MAGIC))   return "image/png";
        if (startsWith(bytes, JPG_MAGIC))   return "image/jpeg";
        if (startsWith(bytes, TIFF_MAGIC1) || startsWith(bytes, TIFF_MAGIC2)) return "image/tiff";
        return "application/octet-stream";
    }

    private boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) return false;
        return Arrays.equals(Arrays.copyOf(data, prefix.length), prefix);
    }
}
