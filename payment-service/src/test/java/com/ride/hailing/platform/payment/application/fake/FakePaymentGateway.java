package com.ride.hailing.platform.payment.application.fake;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.ride.hailing.platform.payment.application.port.outbound.GatewayDecision;
import com.ride.hailing.platform.payment.application.port.outbound.PaymentGatewayPort;
import com.ride.hailing.platform.payment.domain.model.Money;

public class FakePaymentGateway implements PaymentGatewayPort {

    private final Map<UUID, String> declinedMethods = new ConcurrentHashMap<>();
    private final List<AuthorizationCall> calls = new ArrayList<>();

    @Override
    public GatewayDecision authorize(UUID idempotencyKey, UUID paymentMethodId, Money amount) {
        calls.add(new AuthorizationCall(idempotencyKey, paymentMethodId, amount));
        String reason = declinedMethods.get(paymentMethodId);
        if (reason != null) return GatewayDecision.declined(reason);
        return GatewayDecision.approve();
    }

    public List<AuthorizationCall> calls() {
        return Collections.unmodifiableList(calls);
    }

    public void declineFor(UUID paymentMethodId, String reason) {
        declinedMethods.put(paymentMethodId, reason);
    }
    
    public record AuthorizationCall(UUID idempotencyKey, UUID paymentMethodId, Money amount) {}
}