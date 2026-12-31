package com.ride.hailing.platform.pricing.infrastructure.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

@Configuration
@ConditionalOnProperty(name = "pricing.topics.declare-inbound", havingValue = "true")
public class InboundTopicConfig {

    private final int partitions;
    private final int replicas;

    public InboundTopicConfig(@Value("${pricing.topics.partitions:3}") int partitions,
                              @Value("${pricing.topics.replicas:1}") int replicas) {
        this.partitions = partitions;
        this.replicas = replicas;
    }

    @Bean
    public KafkaAdmin.NewTopics inboundTopics() {
        return new KafkaAdmin.NewTopics(
                topic(KafkaTopics.TOPIC_TRIP_EVENTS),
                topic(KafkaTopics.TOPIC_DRIVER_EVENTS));
    }

    private NewTopic topic(String name) {
        return TopicBuilder.name(name)
                    .partitions(partitions)
                    .replicas(replicas)
                    .build();
    }
}