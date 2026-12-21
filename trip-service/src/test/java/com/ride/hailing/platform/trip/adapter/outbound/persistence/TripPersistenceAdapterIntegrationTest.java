package com.ride.hailing.platform.trip.adapter.outbound.persistence;

import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.ride.hailing.platform.trip.domain.model.Location;
import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.Trip;
import com.ride.hailing.platform.trip.domain.model.TripStatus;
import com.ride.hailing.platform.trip.domain.model.Waypoint;
import com.ride.hailing.platform.trip.domain.model.WaypointType;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
@Import(TripPersistenceAdapter.class)
public class TripPersistenceAdapterIntegrationTest {
    
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private static final UUID RIDER_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID PAYMENT_METHOD_ID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID DRIVER_ID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    private static final UUID AUTH_ID = UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");
    private static final String INR = "INR";

    @Autowired
    private TripPersistenceAdapter tripPersistenceAdapter;

    @Autowired
    private TestEntityManager testEntityManager;

    private static List<Waypoint> sampleWaypoints() {
        return List.of(
                new Waypoint(0, WaypointType.PICKUP, new Location(12.9716, 77.5946)),
                new Waypoint(1, WaypointType.VIA, new Location(12.9950, 77.5960)),
                new Waypoint(2, WaypointType.DROPOFF, new Location(13.0358, 77.5970))
        );
    }

    private static Money money(String amount) {
        return Money.of(amount, INR);
    }

    @Test
    void saveAndFindByIdPersistsAllFieldsAndPreservesWaypointOrder() {
        List<Waypoint> waypoints = sampleWaypoints();
        Trip trip = Trip.request(RIDER_ID, PAYMENT_METHOD_ID, waypoints);

        Trip savedTrip = tripPersistenceAdapter.save(trip);
        testEntityManager.flush();
        testEntityManager.clear();

        Trip findTrip = tripPersistenceAdapter.findById(savedTrip.getTripId()).orElseThrow();

        assertThat(findTrip.getTripId()).isEqualTo(trip.getTripId());
        assertThat(findTrip.getRiderId()).isEqualTo(RIDER_ID);
        assertThat(findTrip.getPaymentMethodId()).isEqualTo(PAYMENT_METHOD_ID);
        assertThat(findTrip.getRequestedAt()).isEqualTo(trip.getRequestedAt().truncatedTo(ChronoUnit.MICROS));
        assertThat(findTrip.getDriverId()).isNull();
        assertThat(findTrip.getPaymentAuthorizationId()).isNull();
        assertThat(findTrip.getEstimatedFare()).isNull();
        assertThat(findTrip.getFinalFare()).isNull();
        assertThat(findTrip.getTripStatus()).isEqualTo(TripStatus.REQUESTED);
        assertThat(findTrip.getWaypoints()).containsExactlyElementsOf(waypoints);
    }

    @Test
    void saveWithEstimatedFarePreservesEstimatedCurrencyOnReload() {
        Trip trip = Trip.request(RIDER_ID, PAYMENT_METHOD_ID, sampleWaypoints());
        trip.recordFareEstimate(money("240.00"));
        tripPersistenceAdapter.save(trip);
        testEntityManager.flush();
        testEntityManager.clear();

        Trip findTrip = tripPersistenceAdapter.findById(trip.getTripId()).orElseThrow();
        assertThat(findTrip.getTripStatus()).isEqualTo(TripStatus.FARE_ESTIMATED);
        assertThat(findTrip.getEstimatedFare()).isEqualTo(money("240.00"));
        assertThat(findTrip.getEstimatedFare().currency().getCurrencyCode()).isEqualTo(INR);
        assertThat(findTrip.getFinalFare()).isNull();
    }

    @Test
    void lifecycleWithSavesBetweenTransitionsPersistsFinalStateAndFares() {
        Trip trip = Trip.request(RIDER_ID, PAYMENT_METHOD_ID, sampleWaypoints());
        trip.recordFareEstimate(money("250.00"));
        tripPersistenceAdapter.save(trip);

        trip.authorizePayment(AUTH_ID);
        tripPersistenceAdapter.save(trip);

        trip.reserveDriver(DRIVER_ID);
        tripPersistenceAdapter.save(trip);

        trip.confirm();
        tripPersistenceAdapter.save(trip);

        trip.start();
        tripPersistenceAdapter.save(trip);

        trip.complete(money("275.00"));
        tripPersistenceAdapter.save(trip);

        testEntityManager.flush();
        testEntityManager.clear();

        Trip findTrip = tripPersistenceAdapter.findById(trip.getTripId()).orElseThrow();

        assertThat(findTrip.getTripStatus()).isEqualTo(TripStatus.COMPLETED);
        assertThat(findTrip.getDriverId()).isEqualTo(DRIVER_ID);
        assertThat(findTrip.getPaymentAuthorizationId()).isEqualTo(AUTH_ID);
        assertThat(findTrip.getEstimatedFare()).isEqualTo(money("250.00"));
        assertThat(findTrip.getFinalFare()).isEqualTo(money("275.00"));
    }

    @Test
    void saveIncrementsOptimisticLockVersionOnUpdate() {
        Trip trip = Trip.request(RIDER_ID, PAYMENT_METHOD_ID, sampleWaypoints());
        tripPersistenceAdapter.save(trip);
        testEntityManager.flush();
        testEntityManager.clear();

        TripJpaEntity firstEntity = testEntityManager.find(TripJpaEntity.class, trip.getTripId().value());
        long initialVersion = firstEntity.getVersion();

        trip.recordFareEstimate(money("190.00"));
        tripPersistenceAdapter.save(trip);
        testEntityManager.flush();
        testEntityManager.clear();

        TripJpaEntity secondEntity = testEntityManager.find(TripJpaEntity.class, trip.getTripId().value());
        assertThat(secondEntity.getVersion()).isGreaterThan(initialVersion);
    }
}
