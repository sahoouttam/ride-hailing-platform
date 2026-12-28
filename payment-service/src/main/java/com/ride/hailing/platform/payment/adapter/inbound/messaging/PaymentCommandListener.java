package com.ride.hailing.platform.payment.adapter.inbound.messaging;

import org.apache.avro.generic.GenericRecord;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.ride.hailing.platform.payment.infrastructure.config.KafkaTopics;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class PaymentCommandListener {
    
    private final PaymentCommandMessageHandler messageHandler;

    public PaymentCommandListener(PaymentCommandMessageHandler messageHandler) {
        this.messageHandler = messageHandler;
    }

    @KafkaListener(
        id = "payment-command-listener", 
        topics = KafkaTopics.TOPIC_PAYMENT_COMMANDS
    )
    public void onMessage(ConsumerRecord<String, GenericRecord> record) {
        if (record.value() == null) {
            log.warn("Skipping tombstone on {}-{}@{}", record.topic(), record.partition(), record.offset());
            return;
        }

        log.debug("Received {} from {}-{}@{}", record.value().getSchema().getName(),
                record.topic(), record.partition(), record.offset());
        messageHandler.handle(record.value());
    }
}
