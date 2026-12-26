package org.emsi.Credit_Service.events;

import org.emsi.Credit_Service.repository.CreditRequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import tools.jackson.databind.json.JsonMapper;

@Component
public class CreditEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(CreditEventPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;
    private final CreditRequestRepository repository;
    private final String topic;
    private final boolean publishOnStartup;

    public CreditEventPublisher(KafkaTemplate<String, String> kafkaTemplate, JsonMapper jsonMapper,
                                CreditRequestRepository repository,
                                @Value("${credit.kafka.events-topic:credit-events}") String topic,
                                @Value("${credit.kafka.publish-on-startup:true}") boolean publishOnStartup) {
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
        this.repository = repository;
        this.topic = topic;
        this.publishOnStartup = publishOnStartup;
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void publish(CreditEvent event) {
        try {
            kafkaTemplate.send(topic, event.reference(), jsonMapper.writeValueAsString(event))
                    .whenComplete((result, error) -> {
                        if (error != null) log.error("Credit request {} not published to Kafka", event.reference(), error);
                    });
        } catch (RuntimeException e) {
            log.error("Credit request {} not published to Kafka", event.reference(), e);
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void publishExistingRequests() {
        if (!publishOnStartup) return;
        repository.findAll().forEach(credit -> publish(CreditEvent.from(credit)));
    }
}
