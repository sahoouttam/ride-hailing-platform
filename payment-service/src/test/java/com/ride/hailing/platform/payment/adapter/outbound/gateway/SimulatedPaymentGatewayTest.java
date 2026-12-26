package com.ride.hailing.platform.payment.adapter.outbound.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.payment.application.port.outbound.GatewayDecision;
import com.ride.hailing.platform.payment.application.port.outbound.gateway.SimulatedPaymentGateway;
import com.ride.hailing.platform.payment.domain.model.Money;

public class SimulatedPaymentGatewayTest {
    
    private final SimulatedPaymentGateway gateway = new SimulatedPaymentGateway();
    private final Money amount = Money.ofMinor(25_000L, "INR");

    @Test
    void approvesOrdinaryPaymentMethod() {
        UUID paymentMethodId = UUID.fromString("22222222-2222-2222-2222-222222222222");

        GatewayDecision gatewayDecision = gateway.authorize(
            UUID.randomUUID(), paymentMethodId, amount);
            
        assertThat(gatewayDecision.approved()).isTrue();
        assertThat(gatewayDecision.declineReason()).isNull();
    }

    @Test
    void declinesPaymentMethodStartingWithZeros() {
        UUID paymentMethodId = UUID.fromString("00000000-0000-0000-0000-000000000001");

        GatewayDecision gatewayDecision = gateway.authorize(
            UUID.randomUUID(), paymentMethodId, amount);
            
        assertThat(gatewayDecision.approved()).isFalse();
        assertThat(gatewayDecision.declineReason()).isEqualTo("CARD_DECLINED");
    }

    @Test
    void sameInputGivesSameDecisionForRepeatedIdempotencyKey() {
        UUID key = UUID.randomUUID();
        UUID paymentMethodId = UUID.fromString("00000000-aaaa-bbbb-cccc-000000000002");

        GatewayDecision first = gateway.authorize(key, paymentMethodId, amount);
        GatewayDecision second = gateway.authorize(key, paymentMethodId, amount);

        assertThat(second).isEqualTo(first);
    }

    @Test
    void rejectsNullArguments() {
        assertThatThrownBy(() -> gateway.authorize(null, UUID.randomUUID(), amount))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> gateway.authorize(UUID.randomUUID(), null, amount))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> gateway.authorize(UUID.randomUUID(), UUID.randomUUID(), null))
                .isInstanceOf(NullPointerException.class);
    }
}
