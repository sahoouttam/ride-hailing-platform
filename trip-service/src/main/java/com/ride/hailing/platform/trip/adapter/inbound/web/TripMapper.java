package com.ride.hailing.platform.trip.adapter.inbound.web;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.ride.hailing.platform.trip.adapter.inbound.web.dto.MoneyResponse;
import com.ride.hailing.platform.trip.adapter.inbound.web.dto.TripResponse;
import com.ride.hailing.platform.trip.adapter.inbound.web.dto.WaypointInput;
import com.ride.hailing.platform.trip.adapter.inbound.web.dto.WaypointResponse;
import com.ride.hailing.platform.trip.domain.model.Location;
import com.ride.hailing.platform.trip.domain.model.Trip;
import com.ride.hailing.platform.trip.domain.model.Waypoint;
import com.ride.hailing.platform.trip.domain.model.WaypointType;

@Component
public class TripMapper {

    public TripResponse toResponse(Trip trip) {
        List<WaypointResponse> waypointResponses = trip.getWaypoints().stream()
                        .map(this::toWaypointResponse)
                        .collect(Collectors.toList());

        MoneyResponse estimatedFare = trip.getEstimatedFare() == null 
            ? null : new MoneyResponse(
                trip.getEstimatedFare().amount(), 
                trip.getEstimatedFare().currency().getCurrencyCode()
            );
        MoneyResponse finalFare = trip.getFinalFare() == null
            ? null : new MoneyResponse(
                trip.getFinalFare().amount(),
                trip.getFinalFare().currency().getCurrencyCode()
            );

        return new TripResponse(
            trip.getTripId().value(), 
            trip.getTripStatus().toString(), 
            trip.getRiderId(), 
            trip.getDriverId(), 
            estimatedFare, 
            finalFare, 
            waypointResponses);
    }
    
    public List<Waypoint> toWaypoints(List<WaypointInput> waypointInputs) {
        if (waypointInputs == null || waypointInputs.size() < 2) {
            throw new IllegalArgumentException("At least 2 waypoints are required");
        }
        List<Waypoint> waypoints = new ArrayList<>();
        int N = waypointInputs.size();
        WaypointInput firstWaypointInput = waypointInputs.get(0);
        waypoints.add(new Waypoint(0, WaypointType.PICKUP, 
            new Location(firstWaypointInput.latitude(), firstWaypointInput.longitude())));
        for (int i = 1; i < N - 1; i++) {
            WaypointInput waypointInput = waypointInputs.get(i);
            waypoints.add(new Waypoint(i, WaypointType.VIA, 
                new Location(waypointInput.latitude(), waypointInput.longitude())));
        }
        WaypointInput lastWaypointInput = waypointInputs.get(N - 1);
        waypoints.add(new Waypoint(N - 1, WaypointType.DROPOFF, 
            new Location(lastWaypointInput.latitude(), lastWaypointInput.longitude())));
        return waypoints;
    }

    private WaypointResponse toWaypointResponse(Waypoint waypoint) {
        return new WaypointResponse(
            waypoint.sequence(), 
            waypoint.waypointType(), 
            waypoint.location().latitude(), 
            waypoint.location().longitude()
        );
    }
}
