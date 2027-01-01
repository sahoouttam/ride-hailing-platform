package com.ride.hailing.platform.matching.adapter.outbound.state;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.apache.kafka.streams.processor.api.MockProcessorContext;
import org.apache.kafka.streams.state.KeyValueStore;
import org.apache.kafka.streams.state.StoreBuilder;
import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.matching.application.fake.MutableClock;
import com.ride.hailing.platform.matching.domain.model.DriverLocation;
import com.ride.hailing.platform.matching.domain.model.GeoPoint;
import com.ride.hailing.platform.matching.domain.model.PendingMatch;
import com.ride.hailing.platform.matching.domain.model.Reservation;

public class StreamsStateAdaptersTest {
    
    private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");
    private static final GeoPoint POINT = new GeoPoint(12.9716, 77.5946);

    private final UUID driver1 = UUID.randomUUID();
    private final UUID driver2 = UUID.randomUUID();
    private final UUID trip = UUID.randomUUID();

    private static <V> KeyValueStore<String, V> open(StoreBuilder<KeyValueStore<String, V>> builder) {
        KeyValueStore<String, V> keyValueStore = builder.withLoggingDisabled().build();
        MockProcessorContext<Object, Object> context = new MockProcessorContext<>();
        keyValueStore.init(context.getStateStoreContext(), keyValueStore);
        return keyValueStore;
    }

    @Test
    void driverLocationsRoundTripAndOverwrite() {
        StreamsDriverLocationAdapter locationAdapter = new StreamsDriverLocationAdapter(
            open(MatchingStores.driverLocations(false)));
        DriverLocation first = new DriverLocation(driver1, POINT, NOW);
        DriverLocation moved = new DriverLocation(driver1, new GeoPoint(12.98, 77.60), NOW.plusSeconds(5));

        locationAdapter.save(first);
        locationAdapter.save(new DriverLocation(driver2, POINT, NOW));
        locationAdapter.save(moved);

        assertThat(locationAdapter.findAll()).hasSize(2)
                    .contains(moved).doesNotContain(first);
    }

    @Test
    void reservationsAreFoundByTripAndByDriverAndDeletedFromBoth() {
        StreamsReservationAdapter reservationAdapter = new StreamsReservationAdapter(
            open(MatchingStores.reservationsByTrip(false)),
            open(MatchingStores.reservationsByDriver(false))
        );

        Reservation reservation = new Reservation(trip, driver1, NOW);
        reservationAdapter.save(reservation);

        assertThat(reservationAdapter.findByTripId(trip)).contains(reservation);
        assertThat(reservationAdapter.findByDriverId(driver1)).contains(reservation);
        reservationAdapter.delete(reservation);
        assertThat(reservationAdapter.findByTripId(trip)).isEmpty();
        assertThat(reservationAdapter.findByDriverId(driver1)).isEmpty();
    }

    @Test
    void exclusionsAccumulateWithoutDuplicatesAndClear() {
        StreamsExclusionAdapter exclusionAdapter = new StreamsExclusionAdapter(
            open(MatchingStores.exclusions(false)));
        assertThat(exclusionAdapter.excludedDrivers(trip)).isEmpty();

        exclusionAdapter.exclude(trip, driver1);
        exclusionAdapter.exclude(trip, driver1);
        exclusionAdapter.exclude(trip, driver2);

        assertThat(exclusionAdapter.excludedDrivers(trip))
                    .containsExactlyInAnyOrder(driver1, driver2);
        exclusionAdapter.clear(trip);
        assertThat(exclusionAdapter.excludedDrivers(trip)).isEmpty();
    }

    @Test
    void pendingMatchesRoundTripAndDelete() {
        StreamsPendingMatchAdapter matchAdapter =
                new StreamsPendingMatchAdapter(open(MatchingStores.pendingMatches(false)));
        PendingMatch pendingMatch = new PendingMatch(trip, POINT, NOW);

        matchAdapter.save(pendingMatch);

        assertThat(matchAdapter.findByTripId(trip)).contains(pendingMatch);
        assertThat(matchAdapter.findAll()).containsExactly(pendingMatch);

        matchAdapter.delete(trip);

        assertThat(matchAdapter.findByTripId(trip)).isEmpty();
        assertThat(matchAdapter.findAll()).isEmpty();
    }

    @Test
    void processedMessageIsClaimedOnlyOnce() {
        StreamsProcessedMessageAdapter messageAdapter = new StreamsProcessedMessageAdapter(
                open(MatchingStores.processedMessages(false)), new MutableClock(NOW));
        UUID messageId = UUID.randomUUID();

        assertThat(messageAdapter.markProcessed(messageId)).isTrue();
        assertThat(messageAdapter.markProcessed(messageId)).isFalse();
    }

    @Test
    void purgeRemovesOnlyOldEntries() {
        MutableClock clock = new MutableClock(NOW);
        StreamsProcessedMessageAdapter adapter = new StreamsProcessedMessageAdapter(
                open(MatchingStores.processedMessages(false)), clock);
        UUID oldMessage = UUID.randomUUID();
        UUID recentMessage = UUID.randomUUID();

        adapter.markProcessed(oldMessage);
        clock.advance(Duration.ofHours(25));
        adapter.markProcessed(recentMessage);

        int purged = adapter.purgeOlderThan(NOW.plus(Duration.ofHours(1)));

        assertThat(purged).isEqualTo(1);
        assertThat(adapter.markProcessed(oldMessage)).isTrue();     
        assertThat(adapter.markProcessed(recentMessage)).isFalse();
    }
}
