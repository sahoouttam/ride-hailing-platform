package com.ride.hailing.platform.matching.infrastructure.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

@Configuration
@ConditionalOnProperty(name = "matching.topics.declare-inbound", havingValue = "true")
public class InboundTopicConfig {

    private final int partitions;
    private final int replicas;

    public InboundTopicConfig(@Value("${matching.topics.partitions:3}") int partitions,
                              @Value("${matching.topics.replicas:1}") int replicas) {
        this.partitions = partitions;
        this.replicas = replicas;
    }

    @Bean
    public KafkaAdmin.NewTopics inboundTopics() {
        return new KafkaAdmin.NewTopics(
                TopicBuilder.name(KafkaTopics.TOPIC_MATCH_COMMANDS).partitions(partitions).replicas(replicas).build(),
                TopicBuilder.name(KafkaTopics.TOPIC_DRIVER_LOCATIONS).partitions(partitions).replicas(replicas).build(),
                TopicBuilder.name(KafkaTopics.TOPIC_DRIVER_EVENTS).partitions(partitions).replicas(replicas).build());
    }
}