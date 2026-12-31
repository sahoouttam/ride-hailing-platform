package com.ride.hailing.platform.pricing.infrastructure.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

@Configuration
public class KafkaTopicConfig {

    private static final String DLT_SUFFIX = ".DLT";

    private final int partitions;
    private final int replicas;

    public KafkaTopicConfig(@Value("${pricing.topics.partitions:3}") int partitions,
                            @Value("${pricing.topics.replicas:1}") int replicas) {
        this.partitions = partitions;
        this.replicas = replicas;
    }

    @Bean
    public KafkaAdmin.NewTopics ownedTopics() {
        return new KafkaAdmin.NewTopics(
                topic(KafkaTopics.TOPIC_FARE_EVENTS),
                topic(KafkaTopics.TOPIC_TRIP_EVENTS + DLT_SUFFIX),
                topic(KafkaTopics.TOPIC_DRIVER_EVENTS + DLT_SUFFIX));
    }

    private NewTopic topic(String name) {
        return TopicBuilder.name(name)
                    .partitions(partitions)
                    .replicas(replicas)
                    .build();
    }
}