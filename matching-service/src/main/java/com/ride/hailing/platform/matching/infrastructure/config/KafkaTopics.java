package com.ride.hailing.platform.matching.infrastructure.config;

public final class KafkaTopics {

    public static final String TOPIC_MATCH_COMMANDS = "match-commands";
    public static final String TOPIC_DRIVER_LOCATIONS = "driver-locations";
    public static final String TOPIC_DRIVER_EVENTS = "driver-events";
    public static final String TOPIC_MATCH_RESULTS = "match-results";

    private KafkaTopics() {
    }
}