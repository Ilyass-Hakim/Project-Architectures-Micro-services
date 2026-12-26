package org.emsi.Analytics_Service.streams;

import java.time.Duration;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.streams.StreamsBuilder;
import org.emsi.Analytics_Service.service.StatsNotifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafkaStreams;
import org.springframework.kafka.config.TopicBuilder;

import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableKafkaStreams
public class KafkaStreamsConfig {

    @Bean
    @ConditionalOnProperty(name = "analytics.create-topic", havingValue = "true", matchIfMissing = true)
    NewTopic operationsTopic(@Value("${analytics.operations-topic}") String topic) {
        return TopicBuilder.name(topic).partitions(1).replicas(1).build();
    }

    @Bean
    @ConditionalOnProperty(name = "analytics.create-topic", havingValue = "true", matchIfMissing = true)
    NewTopic creditsTopic(@Value("${analytics.credit-topic}") String topic) {
        return TopicBuilder.name(topic).partitions(1).replicas(1).build();
    }

    @Bean
    CreditsTopology creditsTopology(StreamsBuilder builder, JsonMapper jsonMapper, StatsNotifier notifier,
                                    @Value("${analytics.credit-topic}") String topic) {
        CreditsTopology topology = new CreditsTopology(topic, jsonMapper, notifier::publishCredit);
        topology.build(builder);
        return topology;
    }

    @Bean
    OperationsTopology operationsTopology(StreamsBuilder builder, JsonMapper jsonMapper, StatsNotifier notifier,
                                          @Value("${analytics.operations-topic}") String topic,
                                          @Value("${analytics.window}") Duration window,
                                          @Value("${analytics.retention}") Duration retention) {
        OperationsTopology topology = new OperationsTopology(topic, window, retention, jsonMapper, notifier::publish);
        topology.build(builder);
        return topology;
    }
}
