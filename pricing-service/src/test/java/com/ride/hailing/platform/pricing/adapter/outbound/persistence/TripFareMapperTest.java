package com.ride.hailing.platform.pricing.adapter.outbound.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.pricing.domain.model.FareStatus;
import com.ride.hailing.platform.pricing.domain.model.Money;
import com.ride.hailing.platform.pricing.domain.model.TripFare;

class TripFareMapperTest {

    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");
    private static final Instant LATER = Instant.parse("2026-12-28T10:30:00Z");

    private final TripFareMapper tripFareMapper = new TripFareMapper();

    @Test
    void estimatedFareRoundTrips() {
        TripFare fare = TripFare.estimate(UUID.randomUUID(), 
                    Money.ofMinor(25_000, "INR"), NOW);

        TripFareJpaEntity jpaEntity = tripFareMapper.toEntity(fare);
        TripFare restored = tripFareMapper.toDomain(jpaEntity);

        assertThat(jpaEntity.getFareStatus()).isEqualTo(FareStatus.ESTIMATED);
        assertThat(jpaEntity.getFinalAmountMinor()).isNull();
        assertThat(jpaEntity.getFinalCurrency()).isNull();
        assertThat(restored.getTripId()).isEqualTo(fare.getTripId());
        assertThat(restored.getFareStatus()).isEqualTo(FareStatus.ESTIMATED);
        assertThat(restored.getEstimatedFare()).isEqualTo(Money.ofMinor(25_000, "INR"));
        assertThat(restored.getFinalFare()).isNull();
        assertThat(restored.pullDomainEvents()).isEmpty();
    }

    @Test
    void updateEntityCopiesFinalFareAndStatus() {
        TripFare fare = TripFare.estimate(UUID.randomUUID(), Money.ofMinor(25_000, "INR"), NOW);
        TripFareJpaEntity entity = tripFareMapper.toEntity(fare);

        fare.finalizeFare(Money.ofMinor(27_500, "INR"), LATER);
        tripFareMapper.updateEntity(entity, fare);

        assertThat(entity.getFareStatus()).isEqualTo(FareStatus.FINALIZED);
        assertThat(entity.getFinalAmountMinor()).isEqualTo(27_500L);
        assertThat(entity.getFinalCurrency()).isEqualTo("INR");
        assertThat(entity.getUpdatedAt()).isEqualTo(LATER);
        assertThat(entity.getEstimatedAmountMinor()).isEqualTo(25_000L);

        TripFare restored = tripFareMapper.toDomain(entity);
        assertThat(restored.getFinalFare()).isEqualTo(Money.ofMinor(27_500, "INR"));
    }
}