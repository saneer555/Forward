package com.forwardos.controller;

import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.domain.enums.ProcessingStep;
import com.forwardos.orchestrator.DocumentStateService;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Properties;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/dlq")
@PreAuthorize("hasRole('ADMIN')")
public class DlqController {

    private final AmqpAdmin amqpAdmin;
    private final DocumentStateService stateService;
    private final RabbitTemplate rabbitTemplate;

    private static final String DLQ_NAME = "document-processing-dlq";
    private static final String MAIN_EXCHANGE = "document-processing-exchange";
    private static final String OCR_ROUTING_KEY = "document.uploaded";

    public DlqController(AmqpAdmin amqpAdmin, DocumentStateService stateService, RabbitTemplate rabbitTemplate) {
        this.amqpAdmin = amqpAdmin;
        this.stateService = stateService;
        this.rabbitTemplate = rabbitTemplate;
    }

    @GetMapping("/count")
    public ResponseEntity<Map<String, Object>> getDlqCount() {
        Properties props = amqpAdmin.getQueueProperties(DLQ_NAME);
        int count = props != null ? (Integer) props.get(RabbitAdmin.QUEUE_MESSAGE_COUNT) : 0;
        return ResponseEntity.ok(Map.of("count", count));
    }

    @PostMapping("/requeue/{stateId}")
    public ResponseEntity<?> requeueMessage(@PathVariable UUID stateId) {
        // Implement requeue: reset state to UPLOADED, re-publish to forwardos.ocr
        DocumentProcessingState state = stateService.findById(stateId)
                .orElseThrow(() -> new IllegalArgumentException("State not found"));

        state.setCurrentStep(ProcessingStep.UPLOADED);
        stateService.save(state);

        rabbitTemplate.convertAndSend(MAIN_EXCHANGE, OCR_ROUTING_KEY, state.getId().toString());

        return ResponseEntity.ok(Map.of("message", "Requeued state " + stateId + " successfully"));
    }
}
