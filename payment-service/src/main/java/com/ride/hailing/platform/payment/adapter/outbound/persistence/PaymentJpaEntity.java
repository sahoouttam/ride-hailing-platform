package com.ride.hailing.platform.payment.adapter.outbound.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

import com.ride.hailing.platform.payment.domain.model.PaymentStatus;

@Entity
@Table(name = "payments")
public class PaymentJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "trip_id", nullable = false, unique = true, updatable = false)
    private UUID tripId;

    @Column(name = "payment_method_id", nullable = false, updatable = false)
    private UUID paymentMethodId;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 16)
    private PaymentStatus paymentStatus;

    @Column(name = "authorized_amount_minor", nullable = false)
    private long authorizedAmountMinor;

    @Column(name = "authorized_currency", nullable = false, length = 3)
    private String authorizedCurrency;

    @Column(name = "captured_amount_minor")
    private Long capturedAmountMinor;

    @Column(name = "captured_currency", length = 3)
    private String capturedCurrency;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected PaymentJpaEntity() {
    }

    public PaymentJpaEntity(UUID id, UUID tripId, UUID paymentMethodId,
            PaymentStatus paymentStatus, long authorizedAmountMinor,
            String authorizedCurrency, Long capturedAmountMinor, String capturedCurrency,
            String failureReason, Instant createdAt, Instant updatedAt, long version) {
        this.id = id;
        this.tripId = tripId;
        this.paymentMethodId = paymentMethodId;
        this.paymentStatus = paymentStatus;
        this.authorizedAmountMinor = authorizedAmountMinor;
        this.authorizedCurrency = authorizedCurrency;
        this.capturedAmountMinor = capturedAmountMinor;
        this.capturedCurrency = capturedCurrency;
        this.failureReason = failureReason;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.version = version;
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

    public UUID getTripId() {
        return tripId;
    }

    public UUID getPaymentMethodId() {
        return paymentMethodId;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public long getAuthorizedAmountMinor() {
        return authorizedAmountMinor;
    }

    public String getAuthorizedCurrency() {
        return authorizedCurrency;
    }

    public Long getCapturedAmountMinor() {
        return capturedAmountMinor;
    }

    public String getCapturedCurrency() {
        return capturedCurrency;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }

    public void setPaymentStatus(PaymentStatus paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public void setCapturedAmountMinor(Long capturedAmountMinor) {
        this.capturedAmountMinor = capturedAmountMinor;
    }

    public void setCapturedCurrency(String capturedCurrency) {
        this.capturedCurrency = capturedCurrency;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
    
}