package com.ride.hailing.platform.trip.infrastructure.config;

public final class KafkaTopics {

    public static final String TOPIC_TRIP_EVENTS = "trip-events";
    public static final String TOPIC_PAYMENT_COMMANDS = "payment-commands";
    public static final String TOPIC_MATCH_COMMANDS = "match-commands";

    private KafkaTopics() {
        
    }
}