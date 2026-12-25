package com.ride.hailing.platform.trip.infrastructure.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

@Configuration
public class InboundTopicConfig {
    
    private final int partitions;
    private final int replicas;

    public InboundTopicConfig(@Value("${trip.topics.partitions:3}") int partitions,
                            @Value("${trip.topics.replicas:1}") int replicas) {
        this.partitions = partitions;
        this.replicas = replicas;
    }

    @Bean
    KafkaAdmin.NewTopics inboundTopics() {
        return new KafkaAdmin.NewTopics(
                topic(KafkaTopics.TOPIC_FARE_EVENTS),
                topic(KafkaTopics.TOPIC_PAYMENT_EVENTS),
                topic(KafkaTopics.TOPIC_MATCH_RESULTS),
                topic(KafkaTopics.TOPIC_DRIVER_EVENTS)
        );
    }

    private NewTopic topic(String name) {
        return TopicBuilder.name(name)
                    .partitions(partitions)
                    .replicas(replicas)
                    .build();
    }
}
