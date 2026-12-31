package com.ride.hailing.platform.pricing.adapter.inbound.messaging;

import org.apache.avro.generic.GenericRecord;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.ride.hailing.platform.pricing.infrastructure.config.KafkaTopics;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class PricingListener {

    private final PricingMessageHandler pricingMessageHandler;

    public PricingListener(PricingMessageHandler pricingMessageHandler) {
        this.pricingMessageHandler = pricingMessageHandler;
    }

    @KafkaListener(id = "pricing-listener",
            topics = {KafkaTopics.TOPIC_TRIP_EVENTS, 
                    KafkaTopics.TOPIC_DRIVER_EVENTS})
    public void onMessage(ConsumerRecord<String, GenericRecord> record) {
        if (record.value() == null) {
            log.warn("Skipping tombstone on {}-{}@{}", record.topic(), record.partition(), record.offset());
            return;
        }
        log.debug("Received {} from {}-{}@{}", record.value().getSchema().getName(),
                record.topic(), record.partition(), record.offset());
        pricingMessageHandler.handle(record.value());
    }
}

