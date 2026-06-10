package com.forwardos.worker;

import com.forwardos.orchestrator.OrchestrationEventPublisher;
import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class WorkerQueueConfig {

    public static final String DLQ_NAME = "forwardos.dlq";
    public static final String DLQ_EXCHANGE = "forwardos.dlq.exchange";

    @Bean
    public Queue dlq() {
        return QueueBuilder.durable(DLQ_NAME).build();
    }

    @Bean
    public DirectExchange dlqExchange() {
        return new DirectExchange(DLQ_EXCHANGE);
    }

    @Bean
    public Binding dlqBinding() {
        return BindingBuilder.bind(dlq()).to(dlqExchange()).with(DLQ_NAME);
    }

    private Map<String, Object> dlqArgs() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", DLQ_EXCHANGE);
        args.put("x-dead-letter-routing-key", DLQ_NAME);
        return args;
    }

    @Bean
    public Queue ocrQueue() {
        return QueueBuilder.durable(OrchestrationEventPublisher.OCR_QUEUE)
                .withArguments(dlqArgs()).build();
    }

    @Bean
    public Queue extractionQueue() {
        return QueueBuilder.durable(OrchestrationEventPublisher.EXTRACTION_QUEUE)
                .withArguments(dlqArgs()).build();
    }

    @Bean
    public Queue templateMatchingQueue() {
        return QueueBuilder.durable(OrchestrationEventPublisher.TEMPLATE_QUEUE)
                .withArguments(dlqArgs()).build();
    }

    @Bean
    public Queue documentGenerationQueue() {
        return QueueBuilder.durable(OrchestrationEventPublisher.GENERATION_QUEUE)
                .withArguments(dlqArgs()).build();
    }
}
