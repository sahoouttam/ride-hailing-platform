package com.ride.hailing.platform.matching.application.service;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import com.ride.hailing.platform.matching.application.fake.FakeDriverLocationPort;
import com.ride.hailing.platform.matching.application.fake.FakeExclusionPort;
import com.ride.hailing.platform.matching.application.fake.FakeMatchResultPublisherPort;
import com.ride.hailing.platform.matching.application.fake.FakePendingMatchPort;
import com.ride.hailing.platform.matching.application.fake.FakeProcessedMessagePort;
import com.ride.hailing.platform.matching.application.fake.FakeReservationPort;
import com.ride.hailing.platform.matching.application.fake.MutableClock;
import com.ride.hailing.platform.matching.domain.event.DriverReserved;
import com.ride.hailing.platform.matching.domain.event.MatchFailed;
import com.ride.hailing.platform.matching.domain.model.Distance;
import com.ride.hailing.platform.matching.domain.model.GeoPoint;
import com.ride.hailing.platform.matching.domain.model.MatchPolicy;

public class MatchingServiceTest {
    
    private static final Instant START = Instant.parse("2027-01-01T10:00:00Z");
    private static final GeoPoint PICKUP = new GeoPoint(12.9716, 77.5946);
    private static final GeoPoint NEAR = new GeoPoint(12.9726, 77.5946);   // ~110 m
    private static final GeoPoint MID = new GeoPoint(12.9800, 77.6000);    // ~1.1 km

    private static final UUID DRIVER_1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID DRIVER_2 = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private MutableClock clock;
    private FakeReservationPort reservationPort;
    private FakeExclusionPort exclusionpPort;
    private FakePendingMatchPort pendingMatchPort;
    private FakeMatchResultPublisherPort matchResultPublisherPort;
    private MatchingService matchingService;

    private UUID tripA;
    private UUID tripB;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(START);
        reservationPort = new FakeReservationPort();
        exclusionpPort = new FakeExclusionPort();
        pendingMatchPort = new FakePendingMatchPort();
        matchResultPublisherPort = new FakeMatchResultPublisherPort();
        matchingService = new MatchingService(new FakeDriverLocationPort(), reservationPort,
                exclusionpPort, pendingMatchPort, new FakeProcessedMessagePort(),
                matchResultPublisherPort,
                new MatchPolicy(Distance.ofMeters(5_000), Duration.ofSeconds(30)),
                clock, 60);
        tripA = UUID.randomUUID();
        tripB = UUID.randomUUID();
    }

    @Test
    void reservesTheNearestDriverAndPublishesDriverReserved() {
        matchingService.updateDriverLocation(DRIVER_1, MID, clock.instant());
        matchingService.updateDriverLocation(DRIVER_2, NEAR, clock.instant());

        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP);

        assertThat(matchResultPublisherPort.eventsOfType(DriverReserved.class))
                .singleElement().satisfies(event -> {
                    assertThat(event.getTripId()).isEqualTo(tripA);
                    assertThat(event.getDriverId()).isEqualTo(DRIVER_2);
                });
        assertThat(reservationPort.findByTripId(tripA).orElseThrow().driverId())
                .isEqualTo(DRIVER_2);
        assertThat(pendingMatchPort.findAll()).isEmpty();
    }

    @Test
    void noDriverMakesTheRequestPending() {
        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP);
        assertThat(matchResultPublisherPort.all()).isEmpty();
        assertThat(pendingMatchPort.findByTripId(tripA)).isPresent();
    }

    @Test
    void staleDriverLocationIsNotMatched() {
        matchingService.updateDriverLocation(DRIVER_1, MID, START.minusSeconds(31));
        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP);
        assertThat(matchResultPublisherPort.all()).isEmpty();
        assertThat(pendingMatchPort.findByTripId(tripA)).isPresent();
    }

    @Test
    void retryReservesADriverThatAppearedLater() {
        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP);
        matchingService.updateDriverLocation(DRIVER_1, NEAR, clock.instant());
        
        matchingService.retryPendingMatches();

        assertThat(matchResultPublisherPort.eventsOfType(DriverReserved.class)).hasSize(1);
        assertThat(pendingMatchPort.findAll()).isEmpty();
    }

    @Test
    void retryFailsTheMatchAfterTheTimeout() {
        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP);
        clock.advance(Duration.ofSeconds(60));

        matchingService.retryPendingMatches();

        assertThat(matchResultPublisherPort.eventsOfType(MatchFailed.class)).singleElement().satisfies(event -> {
            assertThat(event.getTripId()).isEqualTo(tripA);
            assertThat(event.getReason()).isEqualTo("NO_DRIVER_AVAILABLE");
        });
        assertThat(pendingMatchPort.findAll()).isEmpty();
    }

    @Test
    void retryBeforeTheTimeoutKeepsWaiting() {
        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP);
        clock.advance(Duration.ofSeconds(30));

        matchingService.retryPendingMatches();

        assertThat(matchResultPublisherPort.all()).isEmpty();
        assertThat(pendingMatchPort.findByTripId(tripA)).isPresent();
    }

    @Test
    void aDriverIsNeverReservedForTwoTrips() {
        matchingService.updateDriverLocation(DRIVER_1, NEAR, clock.instant());

        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP);
        matchingService.requestMatch(UUID.randomUUID(), tripB, PICKUP);

        assertThat(matchResultPublisherPort.eventsOfType(DriverReserved.class))
                .singleElement().satisfies(
                    event -> assertThat(event.getTripId()).isEqualTo(tripA));
        assertThat(pendingMatchPort.findByTripId(tripB)).isPresent();
    }

    @Test
    void releaseThenRematchSkipsTheDriverWhoRejected() {
        matchingService.updateDriverLocation(DRIVER_1, NEAR, clock.instant());
        matchingService.updateDriverLocation(DRIVER_2, MID, clock.instant());
        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP);

        matchingService.releaseReservation(UUID.randomUUID(), tripA, DRIVER_1);
        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP);


        assertThat(matchResultPublisherPort.eventsOfType(DriverReserved.class)).hasSize(2);
        assertThat(reservationPort.findByTripId(tripA).orElseThrow().driverId()).isEqualTo(DRIVER_2);
    }

    @Test
    void releasedDriverCanBeReservedByAnotherTrip() {
        matchingService.updateDriverLocation(DRIVER_1, NEAR, clock.instant());
        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP);
        matchingService.releaseReservation(UUID.randomUUID(), tripA, DRIVER_1);

        matchingService.requestMatch(UUID.randomUUID(), tripB, PICKUP);

        assertThat(reservationPort.findByTripId(tripB).orElseThrow().driverId()).isEqualTo(DRIVER_1);
    }

    @Test
    void duplicateCommandIdIsIgnored() {
        matchingService.updateDriverLocation(DRIVER_1, NEAR, clock.instant());
        UUID commandId = UUID.randomUUID();

        matchingService.requestMatch(commandId, tripA, PICKUP);
        matchingService.requestMatch(commandId, tripA, PICKUP);

        assertThat(matchResultPublisherPort.all()).hasSize(1);
    }

    @Test
    void requestForAnAlreadyReservedTripIsIgnored() {
        matchingService.updateDriverLocation(DRIVER_1, NEAR, clock.instant());
        matchingService.updateDriverLocation(DRIVER_2, MID, clock.instant());
        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP);
        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP);

        assertThat(matchResultPublisherPort.all()).hasSize(1);
        assertThat(reservationPort.findByTripId(tripA).orElseThrow().driverId()).isEqualTo(DRIVER_1);
    }

    @Test
    void completingATripFreesTheDriverAndClearsExclusions() {
        matchingService.updateDriverLocation(DRIVER_1, NEAR, clock.instant());
        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP);
        matchingService.releaseReservation(UUID.randomUUID(), tripA, DRIVER_1);
        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP); 
        assertThat(exclusionpPort.excludedDrivers(tripA)).containsExactly(DRIVER_1);

        matchingService.completeTrip(UUID.randomUUID(), tripA, DRIVER_1);

        assertThat(exclusionpPort.excludedDrivers(tripA)).isEmpty();
        assertThat(reservationPort.findByDriverId(DRIVER_1)).isEmpty();
    }

    @Test
    void completingATripReleasesItsReservation() {
        matchingService.updateDriverLocation(DRIVER_1, NEAR, clock.instant());
        matchingService.requestMatch(UUID.randomUUID(), tripA, PICKUP);

        matchingService.completeTrip(UUID.randomUUID(), tripA, DRIVER_1);
        matchingService.requestMatch(UUID.randomUUID(), tripB, PICKUP);

        assertThat(reservationPort.findByTripId(tripB).orElseThrow().driverId()).isEqualTo(DRIVER_1);
    }
}
