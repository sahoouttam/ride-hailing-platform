package com.ride.hailing.platform.trip.adapter.inbound.messaging;

import org.apache.avro.generic.GenericRecord;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.ride.hailing.platform.trip.infrastructure.config.KafkaTopics;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class TripSagaListener {
    
    private final TripSagaMessageHandler sagaMessageHandler;

    public TripSagaListener(TripSagaMessageHandler sagaMessageHandler) {
        this.sagaMessageHandler = sagaMessageHandler;
    }

    @KafkaListener(
        id = "trip-saga-listener",
        topics = {
            KafkaTopics.TOPIC_FARE_EVENTS,
            KafkaTopics.TOPIC_PAYMENT_EVENTS,
            KafkaTopics.TOPIC_MATCH_RESULTS,
            KafkaTopics.TOPIC_DRIVER_EVENTS
        }
    )
    public void onMessage(ConsumerRecord<String, GenericRecord> record) {
        if (record.value() == null) {
            log.warn("Skipping tombstone on {}-{}@{}", record.topic(), record.partition(), record.offset());
            return;
        }

        log.debug("Received {} from {}-{}@{}", record.value().getSchema().getName(),
                record.topic(), record.partition(), record.offset());
        sagaMessageHandler.handle(record.value());
    }
}
