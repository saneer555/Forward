package com.forwardos.orchestrator;

import com.forwardos.domain.enums.ProcessingStep;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Publishes processing jobs to RabbitMQ queues.
 * Each processing step has its own queue for worker consumption.
 */
@Component
public class OrchestrationEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrchestrationEventPublisher.class);

    public static final String OCR_QUEUE = "forwardos.ocr";
    public static final String EXTRACTION_QUEUE = "forwardos.extraction";
    public static final String TEMPLATE_QUEUE = "forwardos.template-matching";
    public static final String GENERATION_QUEUE = "forwardos.document-generation";

    private final RabbitTemplate rabbitTemplate;

    public OrchestrationEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * Publish a job to the appropriate queue based on the target step.
     * Message payload is the state ID (Long) as a string.
     */
    public void publishNextStep(Long stateId, ProcessingStep targetStep) {
        String queue = getQueueForStep(targetStep);
        if (queue == null) {
            log.debug("No queue for step {} (terminal state)", targetStep);
            return;
        }

        String message = stateId.toString();
        rabbitTemplate.convertAndSend(queue, message);
        log.info("Published job {} to queue {}", stateId, queue);
    }

    private String getQueueForStep(ProcessingStep step) {
        return switch (step) {
            case OCR -> OCR_QUEUE;
            case EXTRACTION -> EXTRACTION_QUEUE;
            case TEMPLATE_MATCHING -> TEMPLATE_QUEUE;
            case DOCUMENT_GENERATION -> GENERATION_QUEUE;
            default -> null;
        };
    }
}
