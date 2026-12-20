package com.ride.hailing.platform.trip.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.trip.domain.event.TripCancelled;
import com.ride.hailing.platform.trip.domain.event.TripCompleted;
import com.ride.hailing.platform.trip.domain.event.TripConfirmed;
import com.ride.hailing.platform.trip.domain.event.TripDriverReleased;
import com.ride.hailing.platform.trip.domain.event.TripDriverReserved;
import com.ride.hailing.platform.trip.domain.event.TripEvent;
import com.ride.hailing.platform.trip.domain.event.TripFareEstimated;
import com.ride.hailing.platform.trip.domain.event.TripPaymentAuthorized;
import com.ride.hailing.platform.trip.domain.event.TripRequested;
import com.ride.hailing.platform.trip.domain.event.TripStarted;
import com.ride.hailing.platform.trip.domain.exception.InvalidTripStateException;

public class TripTest {
    
    private static final UUID RIDER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID PAYMENT_METHOD_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID DRIVER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID AUTH_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final String INR = "INR";

    private static List<Waypoint> validWaypoints() {
        return List.of(
                new Waypoint(0, WaypointType.PICKUP, new Location(12.9716, 77.5946)),
                new Waypoint(1, WaypointType.DROPOFF, new Location(13.0358, 77.5970))
        );
    }

    private static Money money(String amount) {
        return Money.of(amount, INR);
    }

    @Test
    void requestGivesRequestedStatusAndRecordsSingleTripRequestedEvent() {
        List<Waypoint> waypoints = validWaypoints();
        Trip trip = Trip.request(RIDER_ID, PAYMENT_METHOD_ID, waypoints);

        assertThat(trip.getTripStatus()).isEqualTo(TripStatus.REQUESTED);
        assertThat(trip.getTripId()).isNotNull();
        assertThat(trip.getRiderId()).isEqualTo(RIDER_ID);
        assertThat(trip.getPaymentMethodId()).isEqualTo(PAYMENT_METHOD_ID);
        assertThat(trip.getWaypoints()).isEqualTo(waypoints);
        assertThat(trip.getDriverId()).isNull();
        assertThat(trip.getPaymentAuthorizationId()).isNull();
        assertThat(trip.getEstimatedFare()).isNull();
        assertThat(trip.getFinalFare()).isNull();

        List<TripEvent> events = trip.pullDomainEvents();
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(TripRequested.class);

        TripRequested tripRequested = (TripRequested) events.get(0);
        assertThat(tripRequested.getTripId()).isEqualTo(trip.getTripId());
        assertThat(tripRequested.getRiderId()).isEqualTo(RIDER_ID);
        assertThat(tripRequested.getPaymentMethodId()).isEqualTo(PAYMENT_METHOD_ID);
        assertThat(tripRequested.getWaypoints()).isEqualTo(waypoints);
        assertThat(tripRequested.getOccurredAt()).isNotNull();
    }

    @Test
    void happyPathRunsThroughToCompletedAndPullDomainEventsDrainsBuffer() {
        Trip trip = Trip.request(RIDER_ID, PAYMENT_METHOD_ID, validWaypoints());
        trip.recordFareEstimate(money("250.00"));
        trip.authorizePayment(AUTH_ID);
        trip.reserveDriver(DRIVER_ID);
        trip.confirm();
        trip.start();
        trip.complete(money("265.00"));

        assertThat(trip.getTripStatus()).isEqualTo(TripStatus.COMPLETED);
        assertThat(trip.getEstimatedFare()).isEqualTo(money("250.00"));
        assertThat(trip.getFinalFare()).isEqualTo(money("265.00"));
        assertThat(trip.getPaymentAuthorizationId()).isEqualTo(AUTH_ID);
        assertThat(trip.getDriverId()).isEqualTo(DRIVER_ID);

        List<TripEvent> events = trip.pullDomainEvents();
        assertThat(events).extracting(event -> (Object) event.getClass()).containsExactly(
            TripRequested.class,
                TripFareEstimated.class,
                TripPaymentAuthorized.class,
                TripDriverReserved.class,
                TripConfirmed.class,
                TripStarted.class,
                TripCompleted.class
        );

        assertThat(trip.pullDomainEvents()).isEmpty();
    }

    @Test
    void releaseDriverForRematchReturnsToPaymentAuthorizedClearsDriverAndEmitsOldDriverId() {
        Trip trip = Trip.request(RIDER_ID, PAYMENT_METHOD_ID, validWaypoints());
        trip.recordFareEstimate(money("180.00"));
        trip.authorizePayment(AUTH_ID);
        trip.reserveDriver(DRIVER_ID);
        trip.pullDomainEvents();

        trip.releaseDriverForRematch();
        assertThat(trip.getTripStatus()).isEqualTo(TripStatus.PAYMENT_AUTHORIZED);
        assertThat(trip.getDriverId()).isNull();

        List<TripEvent> events = trip.pullDomainEvents();
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(TripDriverReleased.class);

        TripDriverReleased tripDriverReleased = (TripDriverReleased) events.get(0);
        assertThat(tripDriverReleased.getTripId()).isEqualTo(trip.getTripId());
        assertThat(tripDriverReleased.getDriverId()).isEqualTo(DRIVER_ID);
    }

    @Test
    void illegalMoveThrowsInvalidTripStateExceptionAndLeavesStateUnchanged() {
        Trip trip = Trip.request(RIDER_ID, PAYMENT_METHOD_ID, validWaypoints());
        trip.cancel("Rider changed plans");
        trip.pullDomainEvents();

        assertThatThrownBy(() -> trip.authorizePayment(AUTH_ID))
                .isInstanceOf(InvalidTripStateException.class)
                .hasMessageContaining(trip.getTripId().toString())
                .hasMessageContaining("CANCELLED")
                .hasMessageContaining("PAYMENT_AUTHORIZED");

        assertThat(trip.getTripStatus()).isEqualTo(TripStatus.CANCELLED);
        assertThat(trip.getPaymentAuthorizationId()).isNull();
        assertThat(trip.pullDomainEvents()).isEmpty();
    }

    @Test
    void cancelBeforeAuthOrMatchRecordsTripCancelledWithNullAuthAndDriver() {
        Trip trip = Trip.request(RIDER_ID, PAYMENT_METHOD_ID, validWaypoints());
        trip.pullDomainEvents();
        trip.cancel("No driver available");

        assertThat(trip.getTripStatus()).isEqualTo(TripStatus.CANCELLED);
        List<TripEvent> events = trip.pullDomainEvents();
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(TripCancelled.class);

        TripCancelled tripCancelled = (TripCancelled) events.get(0);
        assertThat(tripCancelled.getTripId()).isEqualTo(trip.getTripId());
        assertThat(tripCancelled.getReason()).isEqualTo("No driver available");
        assertThat(tripCancelled.getAuthorizationId()).isNull();
        assertThat(tripCancelled.getDriverId()).isNull();
    }

    @Test
    void cancelAfterAuthAndReservationCarriesBothAuthorizationIdAndDriverId() {
        Trip trip = Trip.request(RIDER_ID, PAYMENT_METHOD_ID, validWaypoints());
        trip.recordFareEstimate(money("220.00"));
        trip.authorizePayment(AUTH_ID);
        trip.reserveDriver(DRIVER_ID);
        trip.pullDomainEvents();

        trip.cancel("Rider cancelled after driver assigned");

        assertThat(trip.getTripStatus()).isEqualTo(TripStatus.CANCELLED);
        List<TripEvent> events = trip.pullDomainEvents();
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(TripCancelled.class);

        TripCancelled cancelled = (TripCancelled) events.get(0);
        assertThat(cancelled.getTripId()).isEqualTo(trip.getTripId());
        assertThat(cancelled.getReason()).isEqualTo("Rider cancelled after driver assigned");
        assertThat(cancelled.getAuthorizationId()).isEqualTo(AUTH_ID);
        assertThat(cancelled.getDriverId()).isEqualTo(DRIVER_ID);
    }

    @Test
    void rehydrate_restoresState_andRecordsNoEvents() {
        TripId id = TripId.newId();
        List<Waypoint> waypoints = validWaypoints();
        Instant requestedAt = Instant.parse("2026-12-20T09:00:00Z");

        Trip trip = Trip.rehydrate(id, RIDER_ID, PAYMENT_METHOD_ID, waypoints, requestedAt,
                DRIVER_ID, AUTH_ID, money("250.00"), 
                null, TripStatus.DRIVER_RESERVED,3L);

        assertThat(trip.getTripId()).isEqualTo(id);
        assertThat(trip.getTripStatus()).isEqualTo(TripStatus.DRIVER_RESERVED);
        assertThat(trip.getDriverId()).isEqualTo(DRIVER_ID);
        assertThat(trip.getPaymentAuthorizationId()).isEqualTo(AUTH_ID);
        assertThat(trip.getEstimatedFare()).isEqualTo(money("250.00"));
        assertThat(trip.getVersion()).isEqualTo(3L);
        assertThat(trip.pullDomainEvents()).isEmpty();
    }

    @Test
    void completeWithZeroFareThrowsIllegalArgumentExceptionAndLeavesStateUnchanged() {
        Trip trip = Trip.request(RIDER_ID, PAYMENT_METHOD_ID, validWaypoints());
        trip.recordFareEstimate(money("250.00"));
        trip.authorizePayment(AUTH_ID);
        trip.reserveDriver(DRIVER_ID);
        trip.confirm();
        trip.start();
        trip.pullDomainEvents();

        assertThatThrownBy(() -> trip.complete(money("0.00")))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(trip.getTripStatus()).isEqualTo(TripStatus.IN_PROGRESS);
        assertThat(trip.getFinalFare()).isNull();
        assertThat(trip.pullDomainEvents()).isEmpty();
    }

    @Test
    void invalidWaypointsAreRejected() {
        Location pickupLoc = new Location(12.9716, 77.5946);
        Location dropoffLoc = new Location(13.0358, 77.5970);

        List<Waypoint> singleWaypoint = List.of(
            new Waypoint(0, WaypointType.PICKUP, pickupLoc)
        );

        assertThatThrownBy(() -> Trip.request(RIDER_ID, PAYMENT_METHOD_ID, singleWaypoint))
                    .isInstanceOf(IllegalArgumentException.class);

        List<Waypoint> wrongFirstType = List.of(
                new Waypoint(0, WaypointType.DROPOFF, pickupLoc),
                new Waypoint(1, WaypointType.DROPOFF, dropoffLoc)
        );

        assertThatThrownBy(() -> Trip.request(RIDER_ID, PAYMENT_METHOD_ID, wrongFirstType))
                    .isInstanceOf(IllegalArgumentException.class);
        
        List<Waypoint> sequenceGap = List.of(
            new Waypoint(0, WaypointType.PICKUP, pickupLoc),
            new Waypoint(2, WaypointType.DROPOFF, dropoffLoc)
        );

        assertThatThrownBy(() -> Trip.request(RIDER_ID, PAYMENT_METHOD_ID, sequenceGap))
                    .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void confirmWithoutReservedDriverThrows() {
        Trip trip = Trip.request(RIDER_ID, PAYMENT_METHOD_ID, validWaypoints());
        trip.recordFareEstimate(money("200.00"));
        trip.authorizePayment(AUTH_ID);
        trip.pullDomainEvents();

        assertThatThrownBy(trip::confirm)
                .isInstanceOf(IllegalStateException.class);

        assertThat(trip.getTripStatus()).isEqualTo(TripStatus.PAYMENT_AUTHORIZED);
        assertThat(trip.pullDomainEvents()).isEmpty();
    }
}
