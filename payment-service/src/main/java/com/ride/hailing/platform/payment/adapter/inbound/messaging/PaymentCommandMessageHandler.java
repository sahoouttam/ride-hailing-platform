package com.ride.hailing.platform.payment.adapter.inbound.messaging;

import java.util.Objects;
import java.util.UUID;

import org.apache.avro.generic.GenericRecord;
import org.springframework.stereotype.Component;

import com.ride.hailing.platform.payment.application.port.inbound.PaymentCommandUseCase;
import com.ride.hailing.platform.payment.domain.model.Money;

@Component
public class PaymentCommandMessageHandler {
    
    private final PaymentCommandUseCase paymentCommandUseCase;

    public PaymentCommandMessageHandler(PaymentCommandUseCase paymentCommandUseCase) {
        this.paymentCommandUseCase = paymentCommandUseCase;
    }

    public void handle(GenericRecord record) {
        Objects.requireNonNull(record, "record must not be null");
        String commandType = record.getSchema().getName();

        switch (commandType) {
            case "AuthorizePayment" -> authorize(record);
            case "CapturePayment" -> capture(record);
            case "VoidAuthorization" -> voidAuthorization(record);
            default -> throw new InvalidInboundMessageException(
                    "Unsupported payment command: " + commandType);
        }
    }

    private void authorize(GenericRecord record) {
        UUID messageId = uuid(record, "commandId");
        UUID tripId = uuid(record, "tripId");
        UUID paymentMethodId = uuid(record, "paymentMethodId");
        Money money = money(record, "amountMinor", "currency");
        paymentCommandUseCase.authorize(messageId, tripId, paymentMethodId, money);
    }

    private void capture(GenericRecord record) {
        UUID messageId = uuid(record, "commandId");
        UUID tripId = uuid(record, "tripId");
        UUID authorizationId = uuid(record, "authorizationId");
        Money money = money(record, "amountMinor", "currency");
        paymentCommandUseCase.capture(messageId, tripId, authorizationId, money);
    }

    private void voidAuthorization(GenericRecord record) {
        UUID messageId = uuid(record, "commandId");
        UUID tripId = uuid(record, "tripId");
        UUID authorizationId = uuid(record, "authorizationId");
        paymentCommandUseCase.voidAuthorization(messageId, tripId, authorizationId);
    }

    private static UUID uuid(GenericRecord record, String field) {
        String value = string(record, field);
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            throw new InvalidInboundMessageException(
                    "Invalid UUID in field " + field + ": " + value, e);
        }
    }

    private static String string(GenericRecord record, String field) {
        Object value = record.getSchema().getField(field) == null ? null : record.get(field);
        if (value == null) {
            throw new InvalidInboundMessageException("Missing required field: " + field);
        }
        return value.toString();
    }

    private static Money money(GenericRecord record, String minorField, String currencyField) {
        Object minor = record.getSchema().getField(minorField) == null ? null : record.get(minorField);
        if (!(minor instanceof Number number)) {
            throw new InvalidInboundMessageException("Expected numeric field: " + minorField);
        }
        String currency = string(record, currencyField);
        try {
            return Money.ofMinor(number.longValue(), currency);
        } catch (IllegalArgumentException e) {
            throw new InvalidInboundMessageException(
                    "Invalid amount/currency: " + number + " " + currency, e);
        }
    }
}
