package com.ride.hailing.platform.trip.application.service;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.trip.application.fake.FakeProcessedMessagePort;
import com.ride.hailing.platform.trip.application.fake.FakeSagaCommandPort;
import com.ride.hailing.platform.trip.application.fake.FakeTripEventPublisher;
import com.ride.hailing.platform.trip.application.fake.FakeTripRepository;
import com.ride.hailing.platform.trip.application.fake.FakeSagaCommandPort.ReleaseReservation;
import com.ride.hailing.platform.trip.application.fake.FakeSagaCommandPort.VoidAuthorization;
import com.ride.hailing.platform.trip.application.port.inbound.RequestTripCommand;
import com.ride.hailing.platform.trip.domain.event.TripCancelled;
import com.ride.hailing.platform.trip.domain.event.TripRequested;
import com.ride.hailing.platform.trip.domain.exception.InvalidTripStateException;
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

public class TripCommandServiceTest {
    
    private static final Money FARE = Money.of("250.00", "INR");

    private FakeTripRepository tripRepository;
    private FakeTripEventPublisher tripEventPublisher;
    private FakeSagaCommandPort sagaCommandPort;
    private FakeProcessedMessagePort processedMessagePort;
    private TripCommandService tripCommandService;
    private TripSagaService tripSagaService;

    private final UUID riderId = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private final UUID paymentMethodId = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private final UUID driverId = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private final UUID paymentId = UUID.fromString("44444444-4444-4444-4444-444444444444");

    @BeforeEach
    void setUp() {
        tripRepository = new FakeTripRepository();
        tripEventPublisher = new FakeTripEventPublisher();
        sagaCommandPort = new FakeSagaCommandPort();
        processedMessagePort = new FakeProcessedMessagePort();
        tripCommandService = new TripCommandService(tripRepository, tripEventPublisher, sagaCommandPort);
        tripSagaService = new TripSagaService(tripRepository, tripEventPublisher,
                                sagaCommandPort, processedMessagePort);
    }

    @Test
    void requestTripSavesRequestedTripAndPublishesTripRequested() {
        RequestTripCommand requestTripCommand = new RequestTripCommand(riderId, paymentMethodId, defaultWaypoints());
        TripId tripId = tripCommandService.requestTrip(requestTripCommand);

        Trip findTrip = tripRepository.findById(tripId).orElseThrow();
        assertThat(findTrip.getTripStatus()).isEqualTo(TripStatus.REQUESTED);
        assertThat(findTrip.getRiderId()).isEqualTo(riderId);
        assertThat(findTrip.getPaymentMethodId()).isEqualTo(paymentMethodId);
        assertThat(tripRepository.saveCount()).isEqualTo(1);

        List<TripRequested> events = tripEventPublisher.eventsOfType(TripRequested.class);
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getTripId()).isEqualTo(tripId);
        assertThat(events.get(0).getRiderId()).isEqualTo(riderId);
        assertThat(events.get(0).getPaymentMethodId()).isEqualTo(paymentMethodId);
    }

    @Test
    void cancelTripVoidsAuthorizationAndReleasesDriverWhenPresent() {
        TripId tripId = driverReservedTrip();
        int savesBefore = tripRepository.saveCount();

        tripCommandService.cancelTrip(tripId, "Rider changed plans");
        Trip findTrip = tripRepository.findById(tripId).orElseThrow();
        assertThat(findTrip.getTripStatus()).isEqualTo(TripStatus.CANCELLED);
        assertThat(tripRepository.saveCount() - savesBefore).isEqualTo(1);
        assertThat(tripEventPublisher.eventsOfType(TripCancelled.class)).hasSize(1);

        List<VoidAuthorization> voidAuthorizations = sagaCommandPort.voidAuthorizations();
        List<ReleaseReservation> releaseReservations = sagaCommandPort.releaseReservations();
        assertThat(voidAuthorizations).containsExactly(new VoidAuthorization(tripId, paymentId));
        assertThat(releaseReservations).containsExactly(new ReleaseReservation(tripId, driverId));
    }

    @Test
    void cancelTripSendsNoCompensatingCommandsWhenNothingAuthorizedOrReserved() {
        Trip trip = Trip.request(riderId, paymentMethodId, defaultWaypoints());
        tripRepository.save(trip);
        int savesBefore = tripRepository.saveCount();

        tripCommandService.cancelTrip(trip.getTripId(), "Changed mind");

        Trip findTrip = tripRepository.findById(trip.getTripId()).orElseThrow();
        assertThat(findTrip.getTripStatus()).isEqualTo(TripStatus.CANCELLED);
        assertThat(tripRepository.saveCount() - savesBefore).isEqualTo(1);
        assertThat(tripEventPublisher.eventsOfType(TripCancelled.class)).hasSize(1);
        assertThat(sagaCommandPort.noCommandsSent()).isTrue();
    }

    @Test
    void cancelMissingTripThrowsTripNotFoundException() {
        TripId missingId = TripId.of(UUID.randomUUID());

        assertThatThrownBy(() -> tripCommandService.cancelTrip(missingId, "Missing"))
                .isInstanceOf(TripNotFoundException.class);
    }

    @Test
    void cancellingTerminalTripThrowsInvalidTripStateException() {
        Trip trip = Trip.request(riderId, paymentMethodId, defaultWaypoints());
        tripRepository.save(trip);
        tripCommandService.cancelTrip(trip.getTripId(), "First cancel");

        assertThatThrownBy(() -> tripCommandService
                .cancelTrip(trip.getTripId(), "Second cancel"))
                .isInstanceOf(InvalidTripStateException.class);

    }

    private TripId driverReservedTrip() {
        Trip trip = Trip.request(riderId, paymentMethodId, defaultWaypoints());
        tripRepository.save(trip);
        TripId tripId = trip.getTripId();

        tripSagaService.onFareEstimated(UUID.randomUUID(), tripId, FARE);
        tripSagaService.onPaymentAuthorized(UUID.randomUUID(), tripId, paymentId);
        tripSagaService.onDriverReserved(UUID.randomUUID(), tripId, driverId);

        assertThat(tripRepository.findById(tripId).orElseThrow().getTripStatus())
                .isEqualTo(TripStatus.DRIVER_RESERVED);
        sagaCommandPort.clear();
        tripEventPublisher.clear();
        return tripId;
    }

    private List<Waypoint> defaultWaypoints() {
        return List.of(
            new Waypoint(0, WaypointType.PICKUP, new Location(12.9716, 77.5946)),
            new Waypoint(1, WaypointType.DROPOFF, new Location(12.9352, 77.6245))
        );
    }
}
