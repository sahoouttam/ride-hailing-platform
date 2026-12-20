package com.ride.hailing.platform.trip.application.service;

import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ride.hailing.platform.trip.application.port.inbound.TripSagaUseCase;
import com.ride.hailing.platform.trip.application.port.outbound.ProcessedMessagePort;
import com.ride.hailing.platform.trip.application.port.outbound.SagaCommandPort;
import com.ride.hailing.platform.trip.application.port.outbound.TripEventPublisherPort;
import com.ride.hailing.platform.trip.application.port.outbound.TripRepositoryPort;
import com.ride.hailing.platform.trip.domain.exception.TripNotFoundException;
import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.Trip;
import com.ride.hailing.platform.trip.domain.model.TripId;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class TripSagaService implements TripSagaUseCase {
    
    private final TripRepositoryPort tripRepositoryPort;
    private final TripEventPublisherPort tripEventPublisherPort;
    private final SagaCommandPort sagaCommandPort;
    private final ProcessedMessagePort processedMessagePort;

    public TripSagaService(TripRepositoryPort tripRepositoryPort, 
                            TripEventPublisherPort tripEventPublisherPort,
                            SagaCommandPort sagaCommandPort, 
                            ProcessedMessagePort processedMessagePort) {
        this.tripRepositoryPort = tripRepositoryPort;
        this.tripEventPublisherPort = tripEventPublisherPort;
        this.sagaCommandPort = sagaCommandPort;
        this.processedMessagePort = processedMessagePort;
    }

    @Override
    @Transactional
    public void onFareEstimated(UUID messageId, TripId tripId, Money fare) {
        if (!claimMessage(messageId, "onFareEstimated", tripId)) return;

        Trip trip = findTripOrThrow(tripId);
        trip.recordFareEstimate(fare);
        saveAndPublish(trip);

        sagaCommandPort.authorizePayment(tripId, trip.getPaymentMethodId(), fare);
    }

    @Override
    @Transactional
    public void onPaymentAuthorized(UUID messageId, TripId tripId, UUID authorizationId) {
        if (!claimMessage(messageId, "onPaymentAuthorized", tripId)) return;

        Trip trip = findTripOrThrow(tripId);
        trip.authorizePayment(authorizationId);
        saveAndPublish(trip);

        sagaCommandPort.requestMatch(tripId, trip.getWaypoints());
    }

    @Override
    @Transactional
    public void onPaymentFailed(UUID messageId, TripId tripId, String reason) {
        if (!claimMessage(messageId, "onPaymentFailed", tripId)) return;

        Trip trip = findTripOrThrow(tripId);
        trip.fail(reason);
        saveAndPublish(trip);
    }

    @Override
    @Transactional
    public void onDriverReserved(UUID messageId, TripId tripId, UUID driverId) {
        if (!claimMessage(messageId, "onDriverReserved", tripId)) return;

        Trip trip = findTripOrThrow(tripId);
        trip.reserveDriver(driverId);
        saveAndPublish(trip);
    }

    @Override
    @Transactional
    public void onDriverAccepted(UUID messageId, TripId tripId) {
        if (!claimMessage(messageId, "onDriverAccepted", tripId)) return;

        Trip trip = findTripOrThrow(tripId);
        trip.confirm();
        saveAndPublish(trip);
    }

    @Override
    @Transactional
    public void onDriverRejectedOrTimedOut(UUID messageId, TripId tripId, String reason) {
        if (!claimMessage(messageId, "onDriverRejectedOrTimedOut", tripId)) return;

        log.info("Driver did not accept trip {} (messageId={}): {}", tripId.value(), messageId, reason);
        Trip trip = findTripOrThrow(tripId);
        UUID releasedDriverId = trip.getDriverId();
        trip.releaseDriverForRematch();
        saveAndPublish(trip);

        if (releasedDriverId != null) {
            sagaCommandPort.releaseReservation(tripId, releasedDriverId);
        }
        sagaCommandPort.requestMatch(tripId, trip.getWaypoints());
    }

    @Override
    @Transactional
    public void onDriverStartedTrip(UUID messageId, TripId tripId) {
        if (!claimMessage(messageId, "onDriverStartedTrip", tripId)) return;
        
        Trip trip = findTripOrThrow(tripId);
        trip.start();
        saveAndPublish(trip);
    }

    @Override
    @Transactional
    public void onFinalFareCalculated(UUID messageId, TripId tripId, Money fare) {
        if (!claimMessage(messageId, "onFinalFareCalculated", tripId)) return;

        Trip trip = findTripOrThrow(tripId);
        sagaCommandPort.capturePayment(tripId, trip.getPaymentAuthorizationId(), fare);
    }

    @Override
    @Transactional
    public void onPaymentCaptured(UUID messageId, TripId tripId, Money capturedAmount) {
        if (!claimMessage(messageId, "onPaymentCaptured", tripId)) return;

        Trip trip = findTripOrThrow(tripId);
        trip.complete(capturedAmount);
        saveAndPublish(trip);
    }

    private Trip findTripOrThrow(TripId tripId) {
        return tripRepositoryPort.findById(tripId)
                .orElseThrow(() -> new TripNotFoundException(tripId));
    }

    private void saveAndPublish(Trip trip) {
        tripRepositoryPort.save(trip);
        tripEventPublisherPort.publish(trip.pullDomainEvents());
    }

    private boolean claimMessage(UUID messageId, String handler, TripId tripId) {
        Objects.requireNonNull(messageId, "messageId must not be null");
        Objects.requireNonNull(tripId, "tripId must not be null");
        if (!processedMessagePort.markProcessed(messageId)) {
            log.debug("Skipping duplicate saga message {} in {} for trip {}", messageId, handler, tripId.value());
            return false;
        }
        return true;
    }
}
