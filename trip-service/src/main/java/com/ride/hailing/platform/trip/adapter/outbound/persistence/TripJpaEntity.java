package com.ride.hailing.platform.trip.adapter.outbound.persistence;

import com.ride.hailing.platform.trip.domain.model.TripStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "trips")
public class TripJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "rider_id", nullable = false)
    private UUID riderId;

    @Column(name = "payment_method_id", nullable = false)
    private UUID paymentMethodId;

    @Column(name = "driver_id")
    private UUID driverId;

    @Column(name = "payment_authorization_id")
    private UUID paymentAuthorizationId;

    @Column(name = "estimated_fare_amount", precision = 19, scale = 2)
    private BigDecimal estimatedFareAmount;

    @Column(name = "estimated_fare_currency", length = 3)
    private String estimatedFareCurrency;

    @Column(name = "final_fare_amount", precision = 19, scale = 2)
    private BigDecimal finalFareAmount;

    @Column(name = "final_fare_currency", length = 3)
    private String finalFareCurrency;

    @Enumerated(EnumType.STRING)
    @Column(name = "trip_status", nullable = false, length = 32)
    private TripStatus tripStatus;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @ElementCollection
    @CollectionTable(name = "trip_waypoints", joinColumns = @JoinColumn(name = "trip_id"))
    @OrderColumn(name = "sequence")
    private List<WaypointEmbeddable> waypoints = new ArrayList<>();

    protected TripJpaEntity() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getRiderId() {
        return riderId;
    }

    public void setRiderId(UUID riderId) {
        this.riderId = riderId;
    }

    public UUID getPaymentMethodId() {
        return paymentMethodId;
    }

    public void setPaymentMethodId(UUID paymentMethodId) {
        this.paymentMethodId = paymentMethodId;
    }

    public UUID getDriverId() {
        return driverId;
    }

    public void setDriverId(UUID driverId) {
        this.driverId = driverId;
    }

    public UUID getPaymentAuthorizationId() {
        return paymentAuthorizationId;
    }

    public void setPaymentAuthorizationId(UUID paymentAuthorizationId) {
        this.paymentAuthorizationId = paymentAuthorizationId;
    }

    public BigDecimal getEstimatedFareAmount() {
        return estimatedFareAmount;
    }

    public void setEstimatedFareAmount(BigDecimal estimatedFareAmount) {
        this.estimatedFareAmount = estimatedFareAmount;
    }

    public String getEstimatedFareCurrency() {
        return estimatedFareCurrency;
    }

    public void setEstimatedFareCurrency(String estimatedFareCurrency) {
        this.estimatedFareCurrency = estimatedFareCurrency;
    }

    public BigDecimal getFinalFareAmount() {
        return finalFareAmount;
    }

    public void setFinalFareAmount(BigDecimal finalFareAmount) {
        this.finalFareAmount = finalFareAmount;
    }

    public String getFinalFareCurrency() {
        return finalFareCurrency;
    }

    public void setFinalFareCurrency(String finalFareCurrency) {
        this.finalFareCurrency = finalFareCurrency;
    }

    public TripStatus getTripStatus() {
        return tripStatus;
    }

    public void setTripStatus(TripStatus tripStatus) {
        this.tripStatus = tripStatus;
    }

    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public void setRequestedAt(Instant requestedAt) {
        this.requestedAt = requestedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public List<WaypointEmbeddable> getWaypoints() {
        return waypoints;
    }

    public void setWaypoints(List<WaypointEmbeddable> waypoints) {
        this.waypoints = waypoints;
    }
}