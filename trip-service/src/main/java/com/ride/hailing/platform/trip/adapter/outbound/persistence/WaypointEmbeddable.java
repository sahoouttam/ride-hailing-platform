package com.ride.hailing.platform.trip.adapter.outbound.persistence;

import com.ride.hailing.platform.trip.domain.model.WaypointType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Embeddable
public class WaypointEmbeddable {

    @Enumerated(EnumType.STRING)
    @Column(name = "waypoint_type", nullable = false, length = 24)
    private WaypointType waypointType;

    @Column(name = "latitude", nullable = false)
    private double latitude;

    @Column(name = "longitude", nullable = false)
    private double longitude;

    protected WaypointEmbeddable() {
    }

    public WaypointEmbeddable(WaypointType waypointType, double latitude, double longitude) {
        this.waypointType = waypointType;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public WaypointType getWaypointType() {
        return waypointType;
    }

    public void setWaypointType(WaypointType waypointType) {
        this.waypointType = waypointType;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }
}