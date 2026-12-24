package com.ride.hailing.platform.trip.infrastructure.config;

public final class KafkaTopics {

    public static final String TOPIC_TRIP_EVENTS = "trip-events";
    public static final String TOPIC_PAYMENT_COMMANDS = "payment-commands";
    public static final String TOPIC_MATCH_COMMANDS = "match-commands";

    public static final String TOPIC_FARE_EVENTS = "fare-events";
    public static final String TOPIC_PAYMENT_EVENTS = "payment-events";
    public static final String TOPIC_MATCH_RESULTS = "match-results";
    public static final String TOPIC_DRIVER_EVENTS = "driver-events";

    private KafkaTopics() {
        
    }
}