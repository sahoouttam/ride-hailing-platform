package com.ride.hailing.platform.trip.adapter.inbound.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.ride.hailing.platform.trip.application.port.inbound.RequestTripCommand;
import com.ride.hailing.platform.trip.application.port.inbound.TripCommandUseCase;
import com.ride.hailing.platform.trip.application.port.inbound.TripQueryUseCase;
import com.ride.hailing.platform.trip.domain.exception.InvalidTripStateException;
import com.ride.hailing.platform.trip.domain.exception.TripNotFoundException;
import com.ride.hailing.platform.trip.domain.model.Location;
import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.Trip;
import com.ride.hailing.platform.trip.domain.model.TripId;
import com.ride.hailing.platform.trip.domain.model.TripStatus;
import com.ride.hailing.platform.trip.domain.model.Waypoint;
import com.ride.hailing.platform.trip.domain.model.WaypointType;

@WebMvcTest(TripController.class)
@Import(TripMapper.class)
public class TripControllerTest {
    
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TripCommandUseCase tripCommandUseCase;

    @MockitoBean
    private TripQueryUseCase tripQueryUseCase;

    @Test
    void createTripReturns201WithLocationAndId() throws Exception {
        UUID riderId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        TripId createdId = TripId.of(UUID.randomUUID());

        when(tripCommandUseCase.requestTrip(any())).thenReturn(createdId);

        String body = """
                {
                  "riderId": "%s",
                  "paymentMethodId": "%s",
                  "waypoints": [
                    {"latitude": 12.9716, "longitude": 77.5946},
                    {"latitude": 12.9352, "longitude": 77.6245}
                  ]
                }
                """.formatted(riderId, paymentMethodId);
        
        mockMvc.perform(post("/api/v1/trips")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/trips/" + createdId.value()))
                .andExpect(jsonPath("$.tripId").value(createdId.value().toString()));
    }

    @Test
    void createTripAssignsWaypointTypesForTwoPoints() throws Exception {
        TripId tripId = TripId.of(UUID.randomUUID());
        when(tripCommandUseCase.requestTrip(any())).thenReturn(tripId);

        String body = """
            {
              "riderId": "%s",
              "paymentMethodId": "%s",
              "waypoints": [
                {"latitude": 12.9716, "longitude": 77.5946},
                {"latitude": 12.9352, "longitude": 77.6245}
              ]
            }
            """.formatted(UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(post("/api/v1/trips")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                .andExpect(status().isCreated());

        ArgumentCaptor<RequestTripCommand> captor = ArgumentCaptor.forClass(RequestTripCommand.class);
        verify(tripCommandUseCase).requestTrip(captor.capture());

        assertThat(captor.getValue().getWaypoints())
                    .extracting(waypoint -> waypoint.waypointType())
                    .containsExactly(WaypointType.PICKUP, WaypointType.DROPOFF);
    }

    @Test
    void createTripAssignsWaypointTypesForFourPoints() throws Exception {
        TripId tripId = TripId.of(UUID.randomUUID());
        when(tripCommandUseCase.requestTrip(any())).thenReturn(tripId);

        String body = """
            {
              "riderId": "%s",
              "paymentMethodId": "%s",
              "waypoints": [
                {"latitude": 12.9716, "longitude": 77.5946},
                {"latitude": 12.9600, "longitude": 77.6000},
                {"latitude": 12.9500, "longitude": 77.6100},
                {"latitude": 12.9352, "longitude": 77.6245}
              ]
            }
            """.formatted(UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(post("/api/v1/trips")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                .andExpect(status().isCreated());
        
        ArgumentCaptor<RequestTripCommand> captor = ArgumentCaptor.forClass(RequestTripCommand.class);
        verify(tripCommandUseCase).requestTrip(captor.capture());

        assertThat(captor.getValue().getWaypoints())
                    .extracting(waypoint -> waypoint.waypointType())
                    .containsExactly(WaypointType.PICKUP, WaypointType.VIA, 
                        WaypointType.VIA, WaypointType.DROPOFF);
    }

    @Test
    void createTripValidationFailureReturns400WithFieldErrors() throws Exception {
        String invalidBody = """
                {
                  "riderId": null,
                  "paymentMethodId": "%s",
                  "waypoints": [
                    {"lat": 95.0, "lng": 77.5946}
                  ]
                }
                """.formatted(UUID.randomUUID());
        
        mockMvc.perform(post("/api/v1/trips")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.riderId").exists())
                .andExpect(jsonPath("$.errors.waypoints").exists());
    }

    @Test
    void getTripReturnsMappedResponse() throws Exception {
        UUID tripId = UUID.randomUUID();
        UUID riderId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        UUID payAuthorizationId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-24T10:00:00Z");

        List<Waypoint> waypoints = List.of(
            new Waypoint(0, WaypointType.PICKUP, new Location(12.9716, 77.5946)),
            new Waypoint(1, WaypointType.DROPOFF, new Location(12.9352, 77.6245))
        );
        Trip trip = Trip.rehydrate(new TripId(tripId), riderId, paymentMethodId, waypoints,
            now, driverId, payAuthorizationId, Money.of("250.00", "INR"),
            Money.of("275.00", "INR"), TripStatus.DRIVER_RESERVED, 1);
        when(tripQueryUseCase.getTrip(new TripId(tripId))).thenReturn(trip);

        mockMvc.perform(get("/api/v1/trips/{tripId}", tripId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tripId").value(tripId.toString()))
                .andExpect(jsonPath("$.tripStatus").value("DRIVER_RESERVED"))
                .andExpect(jsonPath("$.riderId").value(riderId.toString()))
                .andExpect(jsonPath("$.driverId").value(driverId.toString()))
                .andExpect(jsonPath("$.estimatedFare.amount").value(250.00))
                .andExpect(jsonPath("$.estimatedFare.currency").value("INR"))
                .andExpect(jsonPath("$.waypoints[0].waypointType").value("PICKUP"))
                .andExpect(jsonPath("$.waypoints[1].waypointType").value("DROPOFF"));
    }

    @Test
    void getTripNotFoundReturns404ProblemDetail() throws Exception {
        TripId tripId = TripId.of(UUID.randomUUID());
        when(tripQueryUseCase.getTrip(tripId)).thenThrow(new TripNotFoundException(tripId));

        mockMvc.perform(get("/api/v1/trips/{tripId}", tripId.value()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getTripMalformedUuidReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/trips/{tripId}", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void cancelTripReturns204AndPassesReason() throws Exception {
        UUID tripId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/trips/{tripId}/cancel", tripId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "Rider changed plans"}
                                """))
                .andExpect(status().isNoContent());
        
        verify(tripCommandUseCase).cancelTrip(new TripId(tripId), "Rider changed plans");
    }

    @Test
    void cancelTripInvalidStateReturns409ProblemDetail() throws Exception {
        UUID tripId = UUID.randomUUID();
        doThrow(new InvalidTripStateException(TripId.of(tripId),
                  TripStatus.COMPLETED, TripStatus.CANCELLED
          )).when(tripCommandUseCase).cancelTrip(TripId.of(tripId), "Too late");
        mockMvc.perform(post("/api/v1/trips/{tripId}/cancel", tripId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "Too late"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }
}
