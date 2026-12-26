package com.ride.hailing.platform.payment.adapter.outbound.persistence;

import java.util.Objects;

import org.springframework.stereotype.Component;

import com.ride.hailing.platform.payment.domain.model.Money;
import com.ride.hailing.platform.payment.domain.model.Payment;
import com.ride.hailing.platform.payment.domain.model.PaymentId;

@Component
public class PaymentMapper {
    
    public PaymentJpaEntity toEntity(Payment payment) {
        Objects.requireNonNull(payment, "payment must not be null");
        Money authorized = payment.getAuthorizedAmount();
        Money captured = payment.getCapturedAmount();

        return new PaymentJpaEntity(payment.getPaymentId().value(), 
                payment.getTripId(), payment.getPaymentMethodId(),
                payment.getPaymentStatus(), authorized.getMinorUnits(),
                authorized.getCurrencyCode(), minorOrNull(captured),
                currencyOrNull(captured), payment.getFailureReason(),
                payment.getCreatedAt(), payment.getUpdatedAt(), payment.getVersion());
    }

    public Payment toDomain(PaymentJpaEntity entity) {
        Objects.requireNonNull(entity, "entity must not be null");
        Money authorized = Money.ofMinor(entity.getAuthorizedAmountMinor(), 
                                        entity.getAuthorizedCurrency());
        Money captured = moneyOrNull(entity.getCapturedAmountMinor(), 
                                        entity.getCapturedCurrency());
        return Payment.rehydrate(PaymentId.of(entity.getId()), entity.getTripId(), 
                    entity.getPaymentMethodId(), entity.getPaymentStatus(), authorized, 
                    captured, entity.getFailureReason(), entity.getVersion(),
                    entity.getCreatedAt(), entity.getUpdatedAt());
    }

    public PaymentJpaEntity updateEntity(PaymentJpaEntity entity, Payment payment) {
        Objects.requireNonNull(entity, "entity must not be null");
        Objects.requireNonNull(payment, "payment must not be null");
        Money captured = payment.getCapturedAmount();

        entity.setPaymentStatus(payment.getPaymentStatus());
        entity.setCapturedAmountMinor(minorOrNull(captured));
        entity.setCapturedCurrency(currencyOrNull(captured));
        entity.setFailureReason(payment.getFailureReason());
        entity.setUpdatedAt(payment.getUpdatedAt());

        return entity;
    }

    private static Long minorOrNull(Money money) {
        return money == null ? null : money.getMinorUnits();
    }

    private static String currencyOrNull(Money money) {
        return money == null ? null : money.getCurrencyCode();
    }

    private static Money moneyOrNull(Long minor, String currency) {
        return minor == null ? null : Money.ofMinor(minor, currency);
    }
}
