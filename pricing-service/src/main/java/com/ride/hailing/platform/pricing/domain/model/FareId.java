package com.ride.hailing.platform.pricing.domain.model;

import java.util.Objects;
import java.util.UUID;

public final class FareId {

    private final UUID value;

    public FareId(UUID value) {
        this.value = Objects.requireNonNull(value, "value must not be null");
    }

    public static FareId newId() {
        return new FareId(UUID.randomUUID());
    }

    public static FareId of(UUID value) {
        return new FareId(value);
    }

    public UUID value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FareId fareId)) {
            return false;
        }
        return value.equals(fareId.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value);
    }

    @Override
    public String toString() {
        return "FareId[value=" + value + "]";
    }
}