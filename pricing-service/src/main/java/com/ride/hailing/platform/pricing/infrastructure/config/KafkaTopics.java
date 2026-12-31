package com.ride.hailing.platform.pricing.infrastructure.config;

public final class KafkaTopics {

    public static final String TOPIC_FARE_EVENTS = "fare-events";
    public static final String TOPIC_TRIP_EVENTS = "trip-events";
    public static final String TOPIC_DRIVER_EVENTS = "driver-events";

    private KafkaTopics() {
    }
}