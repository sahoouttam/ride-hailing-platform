package com.ride.hailing.platform.trip.application.service;

import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ride.hailing.platform.trip.application.port.inbound.RequestTripCommand;
import com.ride.hailing.platform.trip.application.port.inbound.TripCommandUseCase;
import com.ride.hailing.platform.trip.application.port.inbound.TripQueryUseCase;
import com.ride.hailing.platform.trip.application.port.outbound.SagaCommandPort;
import com.ride.hailing.platform.trip.application.port.outbound.TripEventPublisherPort;
import com.ride.hailing.platform.trip.application.port.outbound.TripRepositoryPort;
import com.ride.hailing.platform.trip.domain.exception.TripNotFoundException;
import com.ride.hailing.platform.trip.domain.model.Trip;
import com.ride.hailing.platform.trip.domain.model.TripId;

@Service
public class TripCommandService implements TripCommandUseCase, TripQueryUseCase {

    private final TripRepositoryPort tripRepositoryPort;
    private final TripEventPublisherPort tripEventPublisherPort;
    private final SagaCommandPort sagaCommandPort;

    public TripCommandService(TripRepositoryPort tripRepositoryPort, 
                            TripEventPublisherPort tripEventPublisherPort,
                            SagaCommandPort sagaCommandPort) {
        this.tripRepositoryPort = tripRepositoryPort;
        this.tripEventPublisherPort = tripEventPublisherPort;
        this.sagaCommandPort = sagaCommandPort;
    }

    @Override
    @Transactional(readOnly = true)
    public Trip getTrip(TripId tripId) {
        Objects.requireNonNull(tripId, "tripId must not be null");
        return findTripOrThrow(tripId);
    }

    @Override
    @Transactional
    public TripId requestTrip(RequestTripCommand requestTripCommand) {
        Objects.requireNonNull(requestTripCommand, "command must not be null");

        Trip trip = Trip.request(requestTripCommand.getRiderId(), 
                requestTripCommand.getPaymentMethodId(), requestTripCommand.getWaypoints());
        saveAndPublish(trip);
        return trip.getTripId();
    }

    @Override
    @Transactional
    public void cancelTrip(TripId tripId, String reason) {
        Objects.requireNonNull(tripId, "tripId must not be null");

        Trip trip = findTripOrThrow(tripId);
        trip.cancel(reason);
        saveAndPublish(trip);

        if (trip.getPaymentAuthorizationId() != null) {
            sagaCommandPort.voidAuthorization(tripId, trip.getPaymentAuthorizationId());
        }
        if (trip.getDriverId() != null) {
            sagaCommandPort.releaseReservation(tripId, trip.getDriverId());
        }
    }

    private Trip findTripOrThrow(TripId tripId) {
        return tripRepositoryPort.findById(tripId)
                .orElseThrow(() -> new TripNotFoundException(tripId));
    }

    private void saveAndPublish(Trip trip) {
        tripRepositoryPort.save(trip);
        tripEventPublisherPort.publish(trip.pullDomainEvents());
    }
    
}
