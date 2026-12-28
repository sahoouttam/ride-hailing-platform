package com.ride.hailing.platform.payment.infrastructure.config;

public final class KafkaTopics {

    public static final String TOPIC_PAYMENT_EVENTS = "payment-events";
    public static final String TOPIC_PAYMENT_COMMANDS = "payment-commands";

    private KafkaTopics() {
    }
}