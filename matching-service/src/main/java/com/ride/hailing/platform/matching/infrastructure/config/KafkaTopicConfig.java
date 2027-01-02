package com.ride.hailing.platform.matching.infrastructure.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

@Configuration
public class KafkaTopicConfig {

    private final int partitions;
    private final int replicas;

    public KafkaTopicConfig(@Value("${matching.topics.partitions:3}") int partitions,
                            @Value("${matching.topics.replicas:1}") int replicas) {
        this.partitions = partitions;
        this.replicas = replicas;
    }

    @Bean
    public KafkaAdmin.NewTopics ownedTopics() {
        return new KafkaAdmin.NewTopics(
                TopicBuilder.name(KafkaTopics.TOPIC_MATCH_RESULTS)
                        .partitions(partitions).replicas(replicas).build());
    }
}