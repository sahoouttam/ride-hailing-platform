package com.ride.hailing.platform.matching.adapter.inbound.streams;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

import org.apache.avro.generic.GenericRecord;
import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.Produced;
import org.apache.kafka.streams.kstream.Repartitioned;

import com.ride.hailing.platform.matching.adapter.outbound.messaging.MatchingEventAvroMapper;
import com.ride.hailing.platform.matching.adapter.outbound.state.MatchingStores;
import com.ride.hailing.platform.matching.domain.model.MatchPolicy;
import com.ride.hailing.platform.matching.infrastructure.config.KafkaTopics;

public class MatchingTopology {
    
    public static final String REGION_KEY = "default";

    private final Serde<GenericRecord> valueSerde;
    private final MatchPolicy matchPolicy;
    private final Clock clock;
    private final long matchTimeoutSeconds;
    private final Duration retryInterval;
    private final boolean persistentStores;

    public MatchingTopology(Serde<GenericRecord> valueSerde, MatchPolicy matchPolicy, 
                        Clock clock, long matchTimeoutSeconds, Duration retryInterval, 
                        boolean persistentStores) {
        this.valueSerde = valueSerde;
        this.matchPolicy = matchPolicy;
        this.clock = clock;
        this.matchTimeoutSeconds = matchTimeoutSeconds;
        this.retryInterval = retryInterval;
        this.persistentStores = persistentStores;
    }

    public void define(StreamsBuilder builder) {
        MatchingStores.all(persistentStores).forEach(builder::addStateStore);
        MatchingEventAvroMapper avroMapper = new MatchingEventAvroMapper();

        builder.stream(
                        List.of(KafkaTopics.TOPIC_MATCH_COMMANDS, 
                                KafkaTopics.TOPIC_DRIVER_LOCATIONS,
                                KafkaTopics.TOPIC_DRIVER_EVENTS),
                        Consumed.with(Serdes.String(), valueSerde))
                .selectKey((key, value) -> REGION_KEY)
                .repartition(Repartitioned.<String, GenericRecord>as("by-region")
                        .withKeySerde(Serdes.String())
                        .withValueSerde(valueSerde)
                        .withNumberOfPartitions(1))
                .process(() -> new MatchingProcessor(matchPolicy, clock, 
                        matchTimeoutSeconds, retryInterval, avroMapper), 
                            MatchingStores.names())
                .to(KafkaTopics.TOPIC_MATCH_RESULTS, 
                        Produced.with(Serdes.String(), valueSerde));
                

    }
}
