package com.ride.hailing.platform.payment.domain.model;

import java.util.Objects;
import java.util.UUID;

public final class PaymentId {

    private final UUID value;

    public PaymentId(UUID value) {
        this.value = Objects.requireNonNull(value, "value must not be null");
    }

    public static PaymentId newId() {
        return new PaymentId(UUID.randomUUID());
    }

    public static PaymentId of(UUID value) {
        return new PaymentId(value);
    }

    public UUID value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PaymentId paymentId)) {
            return false;
        }
        return value.equals(paymentId.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value);
    }

    @Override
    public String toString() {
        return "PaymentId[value=" + value + "]";
    }
}