package com.forwardos.controller;

import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.domain.enums.ProcessingStep;
import com.forwardos.orchestrator.DocumentStateService;
import com.forwardos.orchestrator.OrchestrationEventPublisher;
import com.forwardos.worker.WorkerQueueConfig;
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
    private final OrchestrationEventPublisher eventPublisher;

    public DlqController(AmqpAdmin amqpAdmin,
                        DocumentStateService stateService,
                        OrchestrationEventPublisher eventPublisher) {
        this.amqpAdmin = amqpAdmin;
        this.stateService = stateService;
        this.eventPublisher = eventPublisher;
    }

    @GetMapping("/count")
    public ResponseEntity<Map<String, Object>> getDlqCount() {
        Properties props = amqpAdmin.getQueueProperties(WorkerQueueConfig.DLQ_NAME);
        int count = props != null ? (Integer) props.get(RabbitAdmin.QUEUE_MESSAGE_COUNT) : 0;
        return ResponseEntity.ok(Map.of("count", count));
    }

    @PostMapping("/requeue/{stateId}")
    public ResponseEntity<?> requeueMessage(@PathVariable Long stateId) {
        DocumentProcessingState state = stateService.findById(stateId)
                .orElseThrow(() -> new IllegalArgumentException("State not found"));

        if (state.getCurrentStep() != ProcessingStep.FAILED) {
            return ResponseEntity.badRequest().body(
                Map.of("error", "Can only requeue FAILED documents. Current step: " + state.getCurrentStep()));
        }

        // Reset to UPLOADED and re-publish OCR task
        DocumentProcessingState reset = stateService.advanceStep(stateId, ProcessingStep.UPLOADED, null, null);
        eventPublisher.publishNextStep(reset.getId(), ProcessingStep.OCR);

        return ResponseEntity.ok(Map.of(
            "message", "Requeued state " + stateId + " successfully",
            "stateId", stateId,
            "currentStep", ProcessingStep.OCR
        ));
    }
}
