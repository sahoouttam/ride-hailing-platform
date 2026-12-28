package com.ride.hailing.platform.payment.adapter.inbound.messaging;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.UUID;

import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.payment.application.port.inbound.PaymentCommandUseCase;
import com.ride.hailing.platform.payment.domain.model.Money;
import com.ride.hailing.platform.payment.infrastructure.outbox.AvroSchemaCatalog;

public class PaymentCommandMessageHandlerTest {
    
    private AvroSchemaCatalog schemaCatalog;
    private PaymentCommandUseCase commandUseCase;
    private PaymentCommandMessageHandler messageHandler;

    @BeforeEach
    void setUp() {
        schemaCatalog = new AvroSchemaCatalog();
        commandUseCase = mock(PaymentCommandUseCase.class);
        messageHandler = new PaymentCommandMessageHandler(commandUseCase);
    }

    @Test
    void authorizePaymentCallsUseCaseWithParsedValues() {
        UUID commandId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();

        GenericRecord record = new GenericData.Record(schemaCatalog.schemaFor("AuthorizePayment"));
        record.put("commandId", commandId);
        record.put("occurredAt", 1L);
        record.put("tripId", tripId.toString());
        record.put("paymentMethodId", paymentMethodId.toString());
        record.put("amountMinor", 25_000L);
        record.put("currency", "INR");

        messageHandler.handle(record);
        verify(commandUseCase).authorize(commandId, tripId, paymentMethodId, Money.ofMinor(25_000L, "INR"));
    }

    @Test
    void capturePaymentCallsUseCase() {
        UUID commandId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        UUID authorizationId = UUID.randomUUID();

        GenericRecord record = new GenericData.Record(schemaCatalog.schemaFor("CapturePayment"));
        record.put("commandId", commandId);
        record.put("occurredAt", 1L);
        record.put("tripId", tripId.toString());
        record.put("authorizationId", authorizationId.toString());
        record.put("amountMinor", 27_500L);
        record.put("currency", "INR");

        messageHandler.handle(record);
        verify(commandUseCase).capture(commandId, tripId, authorizationId, Money.ofMinor(27_500L, "INR"));
    }

    @Test
    void voidAuthorizationCallsUseCase() {
        UUID commandId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        UUID authorizationId = UUID.randomUUID();

        GenericRecord record = new GenericData.Record(schemaCatalog.schemaFor("VoidAuthorization"));
        record.put("commandId", commandId);
        record.put("occurredAt", 1L);
        record.put("tripId", tripId.toString());
        record.put("authorizationId", authorizationId.toString());
        record.put("reason", "TRIP_CANCELLED");

        messageHandler.handle(record);
        verify(commandUseCase).voidAuthorization(commandId, tripId, authorizationId);
    }

    @Test
    void invalidUuidIsRejectedWithoutCallingUseCase() {
        UUID tripId = UUID.randomUUID();
        UUID authorizationId = UUID.randomUUID();

        GenericRecord record = new GenericData.Record(schemaCatalog.schemaFor("VoidAuthorization"));
        record.put("commandId", "not-a-uuid");
        record.put("occurredAt", 1L);
        record.put("tripId", tripId.toString());
        record.put("authorizationId", authorizationId.toString());
        record.put("reason", "X");

        assertThatThrownBy(() -> messageHandler.handle(record))
                .isInstanceOf(InvalidInboundMessageException.class);
        verifyNoInteractions(commandUseCase);
    }

    @Test
    void unsupportedCommandTypeIsRejected() {
        GenericRecord record = new GenericData.Record(schemaCatalog.schemaFor("PaymentFailed"));
        record.put("eventId", UUID.randomUUID().toString());
        record.put("occurredAt", 1L);
        record.put("tripId", UUID.randomUUID().toString());
        record.put("reason", "X");

        assertThatThrownBy(() -> messageHandler.handle(record))
                .isInstanceOf(InvalidInboundMessageException.class);
        verifyNoInteractions(commandUseCase);
    }
}
