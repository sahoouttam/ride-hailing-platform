package com.ride.hailing.platform.trip.application.fake;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.ride.hailing.platform.trip.application.port.outbound.SagaCommandPort;
import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.TripId;
import com.ride.hailing.platform.trip.domain.model.Waypoint;

public class FakeSagaCommandPort implements SagaCommandPort {

    public record AuthorizePayment(TripId tripId, UUID paymentMethodId, Money amount) {}
    public record CapturePayment(TripId tripId, UUID authorizationId, Money amount) {}
    public record VoidAuthorization(TripId tripId, UUID authorizationId) {}
    public record RequestMatch(TripId tripId, List<Waypoint> waypoints) {}
    public record ReleaseReservation(TripId tripId, UUID driverId) {}

    private final List<AuthorizePayment> authorizePayments = new ArrayList<>();
    private final List<CapturePayment> capturePayments = new ArrayList<>();
    private final List<VoidAuthorization> voidAuthorizations = new ArrayList<>();
    private final List<RequestMatch> requestMatches = new ArrayList<>();
    private final List<ReleaseReservation> releaseReservations = new ArrayList<>();

    @Override
    public void authorizePayment(TripId tripId, UUID paymentMethodId, Money amount) {
        authorizePayments.add(new AuthorizePayment(tripId, paymentMethodId, amount));
    }

    @Override
    public void capturePayment(TripId tripId, UUID authorizationId, Money amount) {
        capturePayments.add(new CapturePayment(tripId, authorizationId, amount));
    }

    @Override
    public void voidAuthorization(TripId tripId, UUID authorizationId) {
        voidAuthorizations.add(new VoidAuthorization(tripId, authorizationId));
    }

    @Override
    public void requestMatch(TripId tripId, List<Waypoint> waypoints) {
        requestMatches.add(new RequestMatch(tripId, waypoints));
    }

    @Override
    public void releaseReservation(TripId tripId, UUID driverId) {
        releaseReservations.add(new ReleaseReservation(tripId, driverId));
    }

    public List<AuthorizePayment> authorizePayments() {
        return List.copyOf(authorizePayments);
    }

    public List<CapturePayment> capturePayments() {
        return List.copyOf(capturePayments);
    }

    public List<VoidAuthorization> voidAuthorizations() {
        return List.copyOf(voidAuthorizations);
    }

    public List<RequestMatch> requestMatches() {
        return List.copyOf(requestMatches);
    }

    public List<ReleaseReservation> releaseReservations() {
        return List.copyOf(releaseReservations);
    }
    
    public boolean noCommandsSent() {
        return authorizePayments.isEmpty() && capturePayments.isEmpty()
            && voidAuthorizations.isEmpty() && requestMatches.isEmpty()
            && releaseReservations.isEmpty();
    }

    public void clear() {
        authorizePayments.clear();
        capturePayments.clear();
        voidAuthorizations.clear();
        requestMatches.clear();
        releaseReservations.clear();
    }
}
