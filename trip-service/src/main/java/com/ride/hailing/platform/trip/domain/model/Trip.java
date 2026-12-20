package com.ride.hailing.platform.trip.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.ride.hailing.platform.trip.domain.event.TripCancelled;
import com.ride.hailing.platform.trip.domain.event.TripCompleted;
import com.ride.hailing.platform.trip.domain.event.TripConfirmed;
import com.ride.hailing.platform.trip.domain.event.TripDriverReleased;
import com.ride.hailing.platform.trip.domain.event.TripDriverReserved;
import com.ride.hailing.platform.trip.domain.event.TripEvent;
import com.ride.hailing.platform.trip.domain.event.TripFailed;
import com.ride.hailing.platform.trip.domain.event.TripFareEstimated;
import com.ride.hailing.platform.trip.domain.event.TripPaymentAuthorized;
import com.ride.hailing.platform.trip.domain.event.TripRequested;
import com.ride.hailing.platform.trip.domain.event.TripStarted;
import com.ride.hailing.platform.trip.domain.exception.InvalidTripStateException;

public class Trip {
    
    private final TripId tripId;
    private final UUID riderId;
    private final UUID paymentMethodId;
    private final List<Waypoint> waypoints;
    private final Instant requestedAt;

    private UUID driverId;
    private UUID paymentAuthorizationId;
    private Money estimatedFare;
    private Money finalFare;
    private TripStatus tripStatus;
    private long version;

    private final List<TripEvent> domainEvents = new ArrayList<>();

    private Trip(TripId tripId, UUID riderId, UUID paymentMethodId, List<Waypoint> waypoints, Instant requestedAt,
            UUID driverId, UUID paymentAuthorizationId, Money estimatedFare, Money finalFare, TripStatus tripStatus,
            long version) {
        this.tripId = Objects.requireNonNull(tripId, "tripId must not be null");
        this.riderId = Objects.requireNonNull(riderId, "riderId must not be null");
        this.paymentMethodId = Objects.requireNonNull(paymentMethodId, "paymentMethodId must not be null");
        this.waypoints = validateWaypoints(waypoints);
        this.requestedAt = Objects.requireNonNull(requestedAt, "requestedAt must not be null");

        this.driverId = driverId;
        this.paymentAuthorizationId = paymentAuthorizationId;
        this.estimatedFare = estimatedFare;
        this.finalFare = finalFare;
        this.tripStatus = Objects.requireNonNull(tripStatus, "status must not be null");
        if (version < 0) {
            throw new IllegalArgumentException("version must be non-negative, got: " + version);
        }
        this.version = version;
    }

    public static Trip request(UUID riderId, UUID paymentMethodId, List<Waypoint> waypoints) {
        Instant now = Instant.now();
        Trip trip = new Trip(TripId.newId(), riderId, paymentMethodId, 
                waypoints, now, null, null, 
                null, null, TripStatus.REQUESTED, 0L);
        TripRequested tripRequested = new TripRequested(trip.getTripId(), now, riderId, paymentMethodId, waypoints);
        trip.domainEvents.add(tripRequested);
        return trip;
    }

    public static Trip rehydrate(TripId tripId, UUID riderId, UUID paymentMethodId, List<Waypoint> waypoints,
            Instant requestedAt, UUID driverId, UUID paymentAuthorizationId, Money estimatedFare,
            Money finalFare, TripStatus status, long version) {
        return new Trip(tripId, riderId, paymentMethodId, waypoints, requestedAt, driverId,
                paymentAuthorizationId, estimatedFare, finalFare, status, version);
    }

    public void recordFareEstimate(Money fare) {
        validatePositiveFare(fare, "Estimated fare");
        transitionTo(TripStatus.FARE_ESTIMATED);
        this.estimatedFare = fare;
        TripFareEstimated tripFareEstimated = new TripFareEstimated(tripId, Instant.now(), fare);
        domainEvents.add(tripFareEstimated);
    }

    public void authorizePayment(UUID authorizationId) {
        Objects.requireNonNull(authorizationId, "paymentAuthorizationId must not be null");
        transitionTo(TripStatus.PAYMENT_AUTHORIZED);
        this.paymentAuthorizationId = authorizationId;
        TripPaymentAuthorized tripPaymentAuthorized = new TripPaymentAuthorized(
            tripId, Instant.now(), authorizationId);
        domainEvents.add(tripPaymentAuthorized);
    }

    public void reserveDriver(UUID reservedDriverId) {
        Objects.requireNonNull(reservedDriverId, "driverId must not be null");
        transitionTo(TripStatus.DRIVER_RESERVED);
        this.driverId = reservedDriverId;
        TripDriverReserved tripDriverReserved = new TripDriverReserved(tripId, Instant.now(), reservedDriverId);
        domainEvents.add(tripDriverReserved);
    }

    public void releaseDriverForRematch() {
        UUID releasedDriverId = this.driverId;
        transitionTo(TripStatus.PAYMENT_AUTHORIZED);
        this.driverId = null;
        TripDriverReleased tripDriverReleased = new TripDriverReleased(tripId, Instant.now(), releasedDriverId);
        domainEvents.add(tripDriverReleased);
    }

    public void confirm() {
        if (this.driverId == null) {
            throw new IllegalStateException("Cannot confirm trip without a reserved driver");
        }
        if (this.paymentAuthorizationId == null) {
            throw new IllegalStateException("Cannot confirm trip without payment authorization");
        }
        transitionTo(TripStatus.CONFIRMED);
        TripConfirmed tripConfirmed = new TripConfirmed(tripId, Instant.now(), riderId, driverId);
        domainEvents.add(tripConfirmed);
    }

    public void start() {
        transitionTo(TripStatus.IN_PROGRESS);
        TripStarted tripStarted = new TripStarted(tripId, Instant.now());
        domainEvents.add(tripStarted);
    }

    public void complete(Money fare) {
        validatePositiveFare(fare, "Final fare");
        transitionTo(TripStatus.COMPLETED);
        this.finalFare = fare;
        TripCompleted tripCompleted = new TripCompleted(tripId, Instant.now(), fare, paymentAuthorizationId);
        domainEvents.add(tripCompleted);
    }

    public void cancel(String reason) {
        validateReason(reason, "Cancellation reason");
        transitionTo(TripStatus.CANCELLED);
        TripCancelled tripCancelled = new TripCancelled(tripId, Instant.now(), reason, paymentAuthorizationId, driverId);
        domainEvents.add(tripCancelled);
    }

    public void fail(String reason) {
        validateReason(reason, "Failure reason");
        transitionTo(TripStatus.FAILED);
        TripFailed tripFailed = new TripFailed(tripId, Instant.now(), reason, paymentAuthorizationId, driverId);
        domainEvents.add(tripFailed);
    }

    public List<TripEvent> pullDomainEvents() {
        List<TripEvent> events = List.copyOf(domainEvents);
        domainEvents.clear();
        return events;
    }

    private void transitionTo(TripStatus next) {
        if (next == null || !this.tripStatus.canTransitionTo(next)) {
            throw new InvalidTripStateException(this.tripId, tripStatus, next);
        }
        this.tripStatus = next;
    }

    private static List<Waypoint> validateWaypoints(List<Waypoint> waypoints) {
        Objects.requireNonNull(waypoints, "waypoints must not be null");
        int size = waypoints.size();
        if (size < 2) {
            throw new IllegalArgumentException("Trip requires at least 2 waypoints (origin and destination)");
        }
        Waypoint first = Objects.requireNonNull(waypoints.get(0), "waypoint at index 0 must not be null");
        if (first.waypointType() != WaypointType.PICKUP) {
            throw new IllegalArgumentException("First waypoint must be PICKUP");
        }
        if (first.sequence() != 0) {
            throw new IllegalArgumentException("First waypoint sequence must be 0, got " + first.sequence());
        }
        Waypoint last = Objects.requireNonNull(waypoints.get(size - 1), "waypoint at index " + (size - 1) + " must not be null");
        if (last.waypointType() != WaypointType.DROPOFF) {
            throw new IllegalArgumentException("Last waypoint must be DROPOFF");
        } 
        if (last.sequence() != size - 1) {
            throw new IllegalArgumentException("Last waypoint sequence must be " + (size - 1) + ", got " + last.sequence());
        }
        for (int i = 1; i < size - 1; i++) {
            Waypoint via = Objects.requireNonNull(waypoints.get(i), "waypoint at index " + i + " must not be null");
            if (via.waypointType() != WaypointType.VIA) {
                throw new IllegalArgumentException("Waypoint at index " + i + " must be VIA, got " + via.waypointType());
            }
            if (via.sequence() != i) {
                throw new IllegalArgumentException(
                        "Waypoint sequence must be contiguous 0.." + (size - 1)
                                + ", expected " + i + " at index " + i + " but got " + via.sequence()
                );
            }
        }
        return List.copyOf(waypoints);
    }

    private static void validatePositiveFare(Money fare, String label) {
        if (fare == null || !fare.isPositive()) {
            throw new IllegalArgumentException(label + " must be positive");
        }
    }

    private static void validateReason(String reason, String label) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(label + " must not be blank");
        }
    }

    public TripId getTripId() {
        return tripId;
    }

    public UUID getRiderId() {
        return riderId;
    }

    public UUID getPaymentMethodId() {
        return paymentMethodId;
    }

    public List<Waypoint> getWaypoints() {
        return waypoints;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public UUID getDriverId() {
        return driverId;
    }

    public UUID getPaymentAuthorizationId() {
        return paymentAuthorizationId;
    }

    public Money getEstimatedFare() {
        return estimatedFare;
    }

    public Money getFinalFare() {
        return finalFare;
    }

    public TripStatus getTripStatus() {
        return tripStatus;
    }

    public long getVersion() {
        return version;
    }

    
}
