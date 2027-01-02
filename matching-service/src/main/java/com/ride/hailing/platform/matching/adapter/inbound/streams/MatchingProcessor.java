package com.ride.hailing.platform.matching.adapter.inbound.streams;

import java.time.Clock;
import java.time.Duration;

import org.apache.avro.generic.GenericRecord;
import org.apache.kafka.streams.processor.PunctuationType;
import org.apache.kafka.streams.processor.api.Processor;
import org.apache.kafka.streams.processor.api.ProcessorContext;
import org.apache.kafka.streams.processor.api.Record;
import org.apache.kafka.streams.state.KeyValueStore;

import com.ride.hailing.platform.matching.adapter.outbound.messaging.MatchingEventAvroMapper;
import com.ride.hailing.platform.matching.adapter.outbound.messaging.StreamsMatchResultPublisher;
import com.ride.hailing.platform.matching.adapter.outbound.state.ExcludedDrivers;
import com.ride.hailing.platform.matching.adapter.outbound.state.MatchingStores;
import com.ride.hailing.platform.matching.adapter.outbound.state.StreamsDriverLocationAdapter;
import com.ride.hailing.platform.matching.adapter.outbound.state.StreamsExclusionAdapter;
import com.ride.hailing.platform.matching.adapter.outbound.state.StreamsPendingMatchAdapter;
import com.ride.hailing.platform.matching.adapter.outbound.state.StreamsProcessedMessageAdapter;
import com.ride.hailing.platform.matching.adapter.outbound.state.StreamsReservationAdapter;
import com.ride.hailing.platform.matching.application.service.MatchingService;
import com.ride.hailing.platform.matching.domain.model.DriverLocation;
import com.ride.hailing.platform.matching.domain.model.MatchPolicy;
import com.ride.hailing.platform.matching.domain.model.PendingMatch;
import com.ride.hailing.platform.matching.domain.model.Reservation;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class MatchingProcessor implements Processor<String, GenericRecord, String, GenericRecord> {
    
    private static final Duration PROCESSED_RETENTION = Duration.ofHours(24);
    private static final Duration PURGE_INTERVAL = Duration.ofHours(1);

    private final MatchPolicy matchPolicy;
    private final Clock clock;
    private final long matchTimeoutSeconds;
    private final Duration retryInterval;
    private final MatchingEventAvroMapper eventMapper;

    private MatchingMessageHandler messageHandler;

    public MatchingProcessor(MatchPolicy matchPolicy, Clock clock, 
                        long matchTimeoutSeconds, Duration retryInterval,
                        MatchingEventAvroMapper eventMapper) {
        this.matchPolicy = matchPolicy;
        this.clock = clock;
        this.matchTimeoutSeconds = matchTimeoutSeconds;
        this.retryInterval = retryInterval;
        this.eventMapper = eventMapper;
    }

    @Override
    public void init(ProcessorContext<String, GenericRecord> context) {
        KeyValueStore<String, DriverLocation> locations = context.getStateStore(
                                    MatchingStores.DRIVER_LOCATIONS);
        KeyValueStore<String, Reservation> byTrip = context.getStateStore(
                                    MatchingStores.RESERVATIONS_BY_TRIP);
        KeyValueStore<String, Reservation> byDriver = context.getStateStore(
                                    MatchingStores.RESERVATIONS_BY_DRIVER);
        KeyValueStore<String, ExcludedDrivers> exclusions = context.getStateStore(
                                    MatchingStores.EXCLUSIONS);
        KeyValueStore<String, PendingMatch> pending = context.getStateStore(
                                    MatchingStores.PENDING_MATCHES);
        KeyValueStore<String, Long> processedStore = context.getStateStore(
                                    MatchingStores.PROCESSED_MESSAGES);

        StreamsProcessedMessageAdapter messageAdapter = new StreamsProcessedMessageAdapter(
                                    processedStore, clock);
        MatchingService matchingService = new MatchingService(
                        new StreamsDriverLocationAdapter(locations), 
                        new StreamsReservationAdapter(byTrip, byDriver), 
                        new StreamsExclusionAdapter(exclusions), 
                        new StreamsPendingMatchAdapter(pending), 
                        messageAdapter, 
                        new StreamsMatchResultPublisher(context, eventMapper), 
                        matchPolicy, clock, matchTimeoutSeconds);
        this.messageHandler = new MatchingMessageHandler(matchingService);

        context.schedule(retryInterval, PunctuationType.WALL_CLOCK_TIME, 
                timestamp -> matchingService.retryPendingMatches());
        context.schedule(PURGE_INTERVAL, PunctuationType.WALL_CLOCK_TIME, 
                timestamp -> messageAdapter.purgeOlderThan(clock.instant()
                                        .minus(PROCESSED_RETENTION)));
    }

    @Override
    public void process(Record<String, GenericRecord> record) {
        if (record.value() == null) {
            log.warn("Skipping tombstone");
            return;
        }
        try {
            messageHandler.handle(record.value());
        } catch (InvalidInboundMessageException e) {
            log.warn("Dropping malformed message: {}", e.getMessage());
        }
    }
    
}
