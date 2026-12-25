package com.ride.hailing.platform.trip.adapter.inbound.web;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.ride.hailing.platform.trip.adapter.inbound.web.dto.CancelTripRequest;
import com.ride.hailing.platform.trip.adapter.inbound.web.dto.CreateTripRequest;
import com.ride.hailing.platform.trip.adapter.inbound.web.dto.CreateTripResponse;
import com.ride.hailing.platform.trip.adapter.inbound.web.dto.TripResponse;
import com.ride.hailing.platform.trip.application.port.inbound.RequestTripCommand;
import com.ride.hailing.platform.trip.application.port.inbound.TripCommandUseCase;
import com.ride.hailing.platform.trip.application.port.inbound.TripQueryUseCase;
import com.ride.hailing.platform.trip.domain.model.Trip;
import com.ride.hailing.platform.trip.domain.model.TripId;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/trips")
public class TripController {
    
    private final TripCommandUseCase tripCommandUseCase;
    private final TripQueryUseCase tripQueryUseCase;
    private final TripMapper tripMapper;

    public TripController(TripCommandUseCase tripCommandUseCase, TripQueryUseCase tripQueryUseCase,
            TripMapper tripMapper) {
        this.tripCommandUseCase = tripCommandUseCase;
        this.tripQueryUseCase = tripQueryUseCase;
        this.tripMapper = tripMapper;
    }

    @PostMapping
    public ResponseEntity<CreateTripResponse> createTrip(
                        @Valid @RequestBody CreateTripRequest createTripRequest) {
        RequestTripCommand requestTripCommand = new RequestTripCommand(
            createTripRequest.riderId(), 
            createTripRequest.paymentMethodId(), 
            tripMapper.toWaypoints(createTripRequest.waypoints())
        );
        TripId tripId = tripCommandUseCase.requestTrip(requestTripCommand);

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                            .path("/{tripId}")
                            .buildAndExpand(tripId.value())
                            .toUri();

        CreateTripResponse createTripResponse = new CreateTripResponse(tripId.value());
        return ResponseEntity.created(location).body(createTripResponse);
    }

    @GetMapping("/{tripId}")
    public ResponseEntity<TripResponse> getTrip(@PathVariable UUID tripId) {
        Trip trip = tripQueryUseCase.getTrip(TripId.of(tripId));
        TripResponse tripResponse = tripMapper.toResponse(trip);
        return ResponseEntity.ok(tripResponse);
    }

    @PostMapping("/{tripId}/cancel")
    public ResponseEntity<Void> cancelTrip(@PathVariable UUID tripId, 
                        @RequestBody(required = false) CancelTripRequest cancelTripRequest) {
        String reason = cancelTripRequest == null ? null : cancelTripRequest.reason();
        tripCommandUseCase.cancelTrip(TripId.of(tripId), reason);
        return ResponseEntity.noContent().build();
    }
}
