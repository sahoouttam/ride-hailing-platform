package com.ride.hailing.platform.pricing.adapter.outbound.persistence;

import org.springframework.stereotype.Component;

import com.ride.hailing.platform.pricing.domain.model.FareId;
import com.ride.hailing.platform.pricing.domain.model.Money;
import com.ride.hailing.platform.pricing.domain.model.TripFare;

@Component
public class TripFareMapper {
    
    public TripFareJpaEntity toEntity(TripFare tripFare) {
        Money finalFare = tripFare.getFinalFare();
        return new TripFareJpaEntity(tripFare.getFareId().value(), tripFare.getTripId(),
            tripFare.getFareStatus(), tripFare.getEstimatedFare().getMinorUnits(),
            tripFare.getEstimatedFare().getCurrency(), minorOrNull(finalFare),
            currencyOrNull(finalFare), tripFare.getCreatedAt(), tripFare.getUpdatedAt()
        );
    }

    public TripFare toDomain(TripFareJpaEntity jpaEntity) {
        Money estimatedFare = Money.ofMinor(jpaEntity.getEstimatedAmountMinor(), 
                                        jpaEntity.getEstimatedCurrency());
        Money finalFare = jpaEntity.getFinalAmountMinor() == null ? null
                : Money.ofMinor(jpaEntity.getFinalAmountMinor(), 
                                jpaEntity.getFinalCurrency());
        
        return TripFare.rehydrate(FareId.of(jpaEntity.getFareId()), jpaEntity.getTripId(), 
                jpaEntity.getFareStatus(), estimatedFare, finalFare, 
                jpaEntity.getCreatedAt(), jpaEntity.getUpdatedAt());
        
    }

    public TripFareJpaEntity updateEntity(TripFareJpaEntity jpaEntity, TripFare tripFare) {
        Money finalFare = tripFare.getFinalFare();
        jpaEntity.setFareStatus(tripFare.getFareStatus());
        jpaEntity.setFinalAmountMinor(minorOrNull(finalFare));
        jpaEntity.setFinalCurrency(currencyOrNull(finalFare));
        jpaEntity.setUpdatedAt(tripFare.getUpdatedAt());
        return jpaEntity;
    }

    private static Long minorOrNull(Money money) {
        return money == null ? null : money.getMinorUnits();
    }

    private static String currencyOrNull(Money money) {
        return money == null ? null : money.getCurrency();
    }
}
