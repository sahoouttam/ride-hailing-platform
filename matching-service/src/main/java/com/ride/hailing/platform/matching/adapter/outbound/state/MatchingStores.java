package com.ride.hailing.platform.matching.adapter.outbound.state;

import java.util.List;

import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.state.KeyValueBytesStoreSupplier;
import org.apache.kafka.streams.state.KeyValueStore;
import org.apache.kafka.streams.state.StoreBuilder;
import org.apache.kafka.streams.state.Stores;

import com.ride.hailing.platform.matching.domain.model.DriverLocation;
import com.ride.hailing.platform.matching.domain.model.PendingMatch;
import com.ride.hailing.platform.matching.domain.model.Reservation;

public class MatchingStores {
    
    public static final String DRIVER_LOCATIONS = "driver-locations-store";
    public static final String RESERVATIONS_BY_TRIP = "reservations-by-trip-store";
    public static final String RESERVATIONS_BY_DRIVER = "reservations-by-driver-store";
    public static final String EXCLUSIONS = "exclusions-store";
    public static final String PENDING_MATCHES = "pending-matches-store";
    public static final String PROCESSED_MESSAGES = "processed-messages-store";

    public static String[] names() {
        return new String[] {DRIVER_LOCATIONS, RESERVATIONS_BY_TRIP, 
            RESERVATIONS_BY_DRIVER, EXCLUSIONS, PENDING_MATCHES, PROCESSED_MESSAGES};
    }

    private MatchingStores() {
    }

    public static StoreBuilder<KeyValueStore<String, DriverLocation>> driverLocations(boolean persistent) {
        return store(DRIVER_LOCATIONS, new JsonSerde<>(DriverLocation.class), persistent);
    }

    public static StoreBuilder<KeyValueStore<String, Reservation>> reservationsByTrip(boolean persistent) {
        return store(RESERVATIONS_BY_TRIP, new JsonSerde<>(Reservation.class), persistent);
    }

    public static StoreBuilder<KeyValueStore<String, Reservation>> reservationsByDriver(boolean persistent) {
        return store(RESERVATIONS_BY_DRIVER, new JsonSerde<>(Reservation.class), persistent);
    }

    public static StoreBuilder<KeyValueStore<String, ExcludedDrivers>> exclusions(boolean persistent) {
        return store(EXCLUSIONS, new JsonSerde<>(ExcludedDrivers.class), persistent);
    }

    public static StoreBuilder<KeyValueStore<String, PendingMatch>> pendingMatches(boolean persistent) {
        return store(PENDING_MATCHES, new JsonSerde<>(PendingMatch.class), persistent);
    }

    public static StoreBuilder<KeyValueStore<String, Long>> processedMessages(boolean persistent) {
        return store(PROCESSED_MESSAGES, Serdes.Long(), persistent);
    }

    public static List<StoreBuilder<?>> all(boolean persistent) {
        return List.of(driverLocations(persistent),
                    reservationsByTrip(persistent),
                    reservationsByDriver(persistent),
                    exclusions(persistent),
                    pendingMatches(persistent),
                    processedMessages(persistent));
    }

    private static <V> StoreBuilder<KeyValueStore<String, V>> store(
                            String name, Serde<V> valueSerde, boolean persistent) {
        KeyValueBytesStoreSupplier storeSupplier = persistent ?
            Stores.persistentKeyValueStore(name) : Stores.inMemoryKeyValueStore(name);
        return Stores.keyValueStoreBuilder(storeSupplier, Serdes.String(), valueSerde);
    }
}
