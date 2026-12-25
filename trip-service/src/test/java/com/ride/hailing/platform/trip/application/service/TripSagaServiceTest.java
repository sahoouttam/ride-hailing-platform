package com.ride.hailing.platform.trip.application.service;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.trip.application.fake.FakeProcessedMessagePort;
import com.ride.hailing.platform.trip.application.fake.FakeSagaCommandPort;
import com.ride.hailing.platform.trip.application.fake.FakeTripEventPublisher;
import com.ride.hailing.platform.trip.application.fake.FakeTripRepository;
import com.ride.hailing.platform.trip.application.fake.FakeSagaCommandPort.AuthorizePayment;
import com.ride.hailing.platform.trip.application.fake.FakeSagaCommandPort.CapturePayment;
import com.ride.hailing.platform.trip.application.fake.FakeSagaCommandPort.ReleaseReservation;
import com.ride.hailing.platform.trip.application.fake.FakeSagaCommandPort.RequestMatch;
import com.ride.hailing.platform.trip.domain.event.TripCompleted;
import com.ride.hailing.platform.trip.domain.event.TripConfirmed;
import com.ride.hailing.platform.trip.domain.event.TripDriverReleased;
import com.ride.hailing.platform.trip.domain.event.TripDriverReserved;
import com.ride.hailing.platform.trip.domain.event.TripFailed;
import com.ride.hailing.platform.trip.domain.event.TripFareEstimated;
import com.ride.hailing.platform.trip.domain.event.TripPaymentAuthorized;
import com.ride.hailing.platform.trip.domain.event.TripStarted;
import com.ride.hailing.platform.trip.domain.exception.TripNotFoundException;
import com.ride.hailing.platform.trip.domain.model.Location;
import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.Trip;
import com.ride.hailing.platform.trip.domain.model.TripId;
import com.ride.hailing.platform.trip.domain.model.TripStatus;
import com.ride.hailing.platform.trip.domain.model.Waypoint;
import com.ride.hailing.platform.trip.domain.model.WaypointType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class TripSagaServiceTest {
    
    private static final Money FARE = Money.of("250.00", "INR");
    private static final Money FINAL_FARE = Money.of("275.00", "INR");

    private final UUID riderId = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private final UUID paymentMethodId = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private final UUID driverId = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private final UUID authorizationId = UUID.fromString("44444444-4444-4444-4444-444444444444");

    private FakeTripRepository tripRepository;
    private FakeTripEventPublisher tripEventPublisher;
    private FakeSagaCommandPort sagaCommandPort;
    private FakeProcessedMessagePort processedMessagePort;
    private TripSagaService sagaService;

    @BeforeEach
    void setUp() {
        tripRepository = new FakeTripRepository();
        tripEventPublisher = new FakeTripEventPublisher();
        sagaCommandPort = new FakeSagaCommandPort();
        processedMessagePort = new FakeProcessedMessagePort();
        sagaService = new TripSagaService(tripRepository, tripEventPublisher,
                sagaCommandPort, processedMessagePort);
    }

    @Test
    void fareEstimatedMovesToFareEstimatedAndAuthorizesPayment() {
        TripId tripId = tripAt(TripStatus.REQUESTED);
        sagaService.onFareEstimated(msg(), tripId, FARE);

        Trip trip = load(tripId);
        assertThat(trip.getTripStatus()).isEqualTo(TripStatus.FARE_ESTIMATED);
        assertThat(trip.getEstimatedFare()).isEqualTo(FARE);
        assertThat(sagaCommandPort.authorizePayments())
                .containsExactly(new AuthorizePayment(tripId, paymentMethodId, FARE));
        assertThat(tripEventPublisher.eventsOfType(TripFareEstimated.class)).hasSize(1);
    }

    @Test
    void paymentAuthorizedStoresAuthorizationAndRequestsMatch() {
        TripId tripId = tripAt(TripStatus.FARE_ESTIMATED);
        sagaService.onPaymentAuthorized(msg(), tripId, authorizationId);

        Trip trip = load(tripId);
        assertThat(trip.getTripStatus()).isEqualTo(TripStatus.PAYMENT_AUTHORIZED);
        assertThat(trip.getPaymentAuthorizationId()).isEqualTo(authorizationId);
        assertThat(sagaCommandPort.requestMatches())
                .containsExactly(new RequestMatch(tripId, waypoints()));
        assertThat(tripEventPublisher.eventsOfType(TripPaymentAuthorized.class)).hasSize(1);
    }

    @Test
    void driverReservedStoresDriver() {
        TripId tripId = tripAt(TripStatus.PAYMENT_AUTHORIZED);

        sagaService.onDriverReserved(msg(), tripId, driverId);

        Trip trip = load(tripId);
        assertThat(trip.getTripStatus()).isEqualTo(TripStatus.DRIVER_RESERVED);
        assertThat(trip.getDriverId()).isEqualTo(driverId);
        assertThat(tripEventPublisher.eventsOfType(TripDriverReserved.class)).hasSize(1);
    }

    @Test
    void driverAcceptedConfirmsTrip() {
        TripId tripId = tripAt(TripStatus.DRIVER_RESERVED);

        sagaService.onDriverAccepted(msg(), tripId);

        assertThat(load(tripId).getTripStatus()).isEqualTo(TripStatus.CONFIRMED);
        assertThat(tripEventPublisher.eventsOfType(TripConfirmed.class)).hasSize(1);
    }

    @Test
    void driverRejectedReleasesReservationAndRequestsNewMatch() {
        TripId tripId = tripAt(TripStatus.DRIVER_RESERVED);

        sagaService.onDriverRejectedOrTimedOut(msg(), tripId, "Driver timed out");

        Trip trip = load(tripId);
        assertThat(trip.getTripStatus()).isEqualTo(TripStatus.PAYMENT_AUTHORIZED);
        assertThat(trip.getDriverId()).isNull();
        assertThat(sagaCommandPort.releaseReservations())
                .containsExactly(new ReleaseReservation(tripId, driverId));
        assertThat(sagaCommandPort.requestMatches())
                .containsExactly(new RequestMatch(tripId, waypoints()));
        assertThat(tripEventPublisher.eventsOfType(TripDriverReleased.class)).hasSize(1);
    }

    @Test
    void driverStartedTripMovesToInProgress() {
        TripId tripId = tripAt(TripStatus.CONFIRMED);

        sagaService.onDriverStartedTrip(msg(), tripId);

        assertThat(load(tripId).getTripStatus()).isEqualTo(TripStatus.IN_PROGRESS);
        assertThat(tripEventPublisher.eventsOfType(TripStarted.class)).hasSize(1);
    }

    @Test
    void finalFareCalculatedCapturesPaymentWithAuthorization() {
        TripId tripId = tripAt(TripStatus.IN_PROGRESS);

        sagaService.onFinalFareCalculated(msg(), tripId, FINAL_FARE);

        assertThat(sagaCommandPort.capturePayments())
                .containsExactly(new CapturePayment(tripId, authorizationId, FINAL_FARE));
    }

    @Test
    void paymentCapturedCompletesTrip() {
        TripId tripId = tripAt(TripStatus.IN_PROGRESS);
        sagaService.onFinalFareCalculated(msg(), tripId, FINAL_FARE);

        sagaService.onPaymentCaptured(msg(), tripId, FINAL_FARE);

        Trip trip = load(tripId);
        assertThat(trip.getTripStatus()).isEqualTo(TripStatus.COMPLETED);
        assertThat(trip.getFinalFare()).isEqualTo(FINAL_FARE);
        assertThat(tripEventPublisher.eventsOfType(TripCompleted.class)).hasSize(1);
    }

    @Test
    void paymentFailedFailsTrip() {
        TripId tripId = tripAt(TripStatus.FARE_ESTIMATED);

        sagaService.onPaymentFailed(msg(), tripId, "Card declined");

        assertThat(load(tripId).getTripStatus()).isEqualTo(TripStatus.FAILED);
        assertThat(tripEventPublisher.eventsOfType(TripFailed.class)).hasSize(1);
        assertThat(sagaCommandPort.noCommandsSent()).isTrue();
    }

    @Test
    void duplicateMessageIsIgnored() {
        TripId tripId = tripAt(TripStatus.REQUESTED);
        UUID messageId = msg();

        sagaService.onFareEstimated(messageId, tripId, FARE);
        sagaService.onFareEstimated(messageId, tripId, FARE);

        assertThat(load(tripId).getTripStatus()).isEqualTo(TripStatus.FARE_ESTIMATED);
        assertThat(sagaCommandPort.authorizePayments()).hasSize(1);
        assertThat(tripEventPublisher.eventsOfType(TripFareEstimated.class)).hasSize(1);
    }

    @Test
    void unknownTripThrowsTripNotFound() {
        TripId missing = TripId.of(UUID.randomUUID());

        assertThatThrownBy(() -> sagaService.onFareEstimated(msg(), missing, FARE))
                .isInstanceOf(TripNotFoundException.class);
    }

    @Test
    void fullHappyPathEndsCompleted() {
        TripId tripId = tripAt(TripStatus.REQUESTED);

        sagaService.onFareEstimated(msg(), tripId, FARE);
        sagaService.onPaymentAuthorized(msg(), tripId, authorizationId);
        sagaService.onDriverReserved(msg(), tripId, driverId);
        sagaService.onDriverAccepted(msg(), tripId);
        sagaService.onDriverStartedTrip(msg(), tripId);
        sagaService.onFinalFareCalculated(msg(), tripId, FINAL_FARE);
        sagaService.onPaymentCaptured(msg(), tripId, FINAL_FARE);

        assertThat(load(tripId).getTripStatus()).isEqualTo(TripStatus.COMPLETED);
        assertThat(sagaCommandPort.authorizePayments()).hasSize(1);
        assertThat(sagaCommandPort.requestMatches()).hasSize(1);
        assertThat(sagaCommandPort.capturePayments()).hasSize(1);
        assertThat(sagaCommandPort.voidAuthorizations()).isEmpty();
        assertThat(sagaCommandPort.releaseReservations()).isEmpty();
    }

    private TripId tripAt(TripStatus target) {
        Trip trip = Trip.request(riderId, paymentMethodId, waypoints());
        tripRepository.save(trip);
        TripId tripId = trip.getTripId();

        if (target != TripStatus.REQUESTED) {
            sagaService.onFareEstimated(msg(), tripId, FARE);
        }
        if (target.ordinal() >= TripStatus.PAYMENT_AUTHORIZED.ordinal()) {
            sagaService.onPaymentAuthorized(msg(), tripId, authorizationId);
        }
        if (target.ordinal() >= TripStatus.DRIVER_RESERVED.ordinal()) {
            sagaService.onDriverReserved(msg(), tripId, driverId);
        }
        if (target.ordinal() >= TripStatus.CONFIRMED.ordinal()) {
            sagaService.onDriverAccepted(msg(), tripId);
        }
        if (target.ordinal() >= TripStatus.IN_PROGRESS.ordinal()) {
            sagaService.onDriverStartedTrip(msg(), tripId);
        }

        assertThat(load(tripId).getTripStatus()).isEqualTo(target);
        sagaCommandPort.clear();
        tripEventPublisher.clear();
        return tripId;
    }

    private Trip load(TripId tripId) {
        return tripRepository.findById(tripId).orElseThrow();
    }

    private List<Waypoint> waypoints() {
        return List.of(
                new Waypoint(0, WaypointType.PICKUP, new Location(12.9716, 77.5946)),
                new Waypoint(1, WaypointType.DROPOFF, new Location(12.9352, 77.6245)));
    }

    private static UUID msg() {
        return UUID.randomUUID();
    }
}
