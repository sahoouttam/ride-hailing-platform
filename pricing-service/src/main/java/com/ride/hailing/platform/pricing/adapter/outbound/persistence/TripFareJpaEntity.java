package com.ride.hailing.platform.pricing.adapter.outbound.persistence;

import java.time.Instant;
import java.util.UUID;

import com.ride.hailing.platform.pricing.domain.model.FareStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "trip_fares")
public class TripFareJpaEntity {

    @Id
    @Column(name = "fare_id", nullable = false, updatable = false)
    private UUID fareId;

    @Column(name = "trip_id", nullable = false, updatable = false, unique = true)
    private UUID tripId;

    @Enumerated(EnumType.STRING)
    @Column(name = "fare_status", nullable = false, length = 16)
    private FareStatus fareStatus;

    @Column(name = "estimated_amount_minor", nullable = false, updatable = false)
    private long estimatedAmountMinor;

    @Column(name = "estimated_currency", nullable = false, updatable = false, length = 3)
    private String estimatedCurrency;

    @Column(name = "final_amount_minor")
    private Long finalAmountMinor;

    @Column(name = "final_currency", length = 3)
    private String finalCurrency;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TripFareJpaEntity() {
    }

    public TripFareJpaEntity(UUID fareId, UUID tripId, FareStatus fareStatus, long estimatedAmountMinor,
                             String estimatedCurrency, Long finalAmountMinor, String finalCurrency,
                             Instant createdAt, Instant updatedAt) {
        this.fareId = fareId;
        this.tripId = tripId;
        this.fareStatus = fareStatus;
        this.estimatedAmountMinor = estimatedAmountMinor;
        this.estimatedCurrency = estimatedCurrency;
        this.finalAmountMinor = finalAmountMinor;
        this.finalCurrency = finalCurrency;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
    
    public UUID getFareId() {
        return fareId;
    }

    public UUID getTripId() {
        return tripId;
    }

    public FareStatus getFareStatus() {
        return fareStatus;
    }

    public long getEstimatedAmountMinor() {
        return estimatedAmountMinor;
    }

    public String getEstimatedCurrency() {
        return estimatedCurrency;
    }

    public Long getFinalAmountMinor() {
        return finalAmountMinor;
    }

    public String getFinalCurrency() {
        return finalCurrency;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setFareStatus(FareStatus fareStatus) {
        this.fareStatus = fareStatus;
    }

    public void setFinalAmountMinor(Long finalAmountMinor) {
        this.finalAmountMinor = finalAmountMinor;
    }

    public void setFinalCurrency(String finalCurrency) {
        this.finalCurrency = finalCurrency;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}