package com.ride.hailing.platform.trip.adapter.outbound.messaging;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ride.hailing.platform.trip.application.port.outbound.SagaCommandPort;
import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.TripId;
import com.ride.hailing.platform.trip.domain.model.Waypoint;
import com.ride.hailing.platform.trip.infrastructure.config.KafkaTopics;
import com.ride.hailing.platform.trip.infrastructure.outbox.AvroSchemaCatalog;
import com.ride.hailing.platform.trip.infrastructure.outbox.OutboxEventService;

@Component
public class OutboxSagaCommandPublisher implements SagaCommandPort {
    
    private final OutboxEventService outboxEventService;
    private final AvroSchemaCatalog avroSchemaCatalog;
    private final Clock clock;

    public OutboxSagaCommandPublisher(OutboxEventService outboxEventService, 
                                    AvroSchemaCatalog avroSchemaCatalog,
                                    Clock clock) {
        this.outboxEventService = outboxEventService;
        this.avroSchemaCatalog = avroSchemaCatalog;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void authorizePayment(TripId tripId, UUID paymentMethodId, Money amount) {
        UUID commandId = UUID.randomUUID();
        String key = tripId.value().toString();
        AvroValueConverters.MinorAmount minorAmount = AvroValueConverters.toMinorAmount(amount);

        Schema schema = avroSchemaCatalog.schemaFor("AuthorizePayment");
        GenericRecord record = new GenericData.Record(schema);
        record.put("commandId", commandId.toString());
        record.put("occurredAt", clock.instant().toEpochMilli());
        record.put("tripId", key);
        record.put("paymentMethodId", paymentMethodId.toString());
        record.put("amountMinor", minorAmount.minor());
        record.put("currency", minorAmount.currency());

        outboxEventService.save(commandId, KafkaTopics.TOPIC_PAYMENT_COMMANDS, key, record);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void capturePayment(TripId tripId, UUID authorizationId, Money amount) {
        UUID commandId = UUID.randomUUID();
        String key = tripId.value().toString();
        AvroValueConverters.MinorAmount minorAmount = AvroValueConverters.toMinorAmount(amount);

        Schema schema = avroSchemaCatalog.schemaFor("CapturePayment");
        GenericRecord record = new GenericData.Record(schema);
        record.put("commandId", commandId.toString());
        record.put("occurredAt", clock.instant().toEpochMilli());
        record.put("tripId", key);
        record.put("authorizationId", authorizationId.toString());
        record.put("amountMinor", minorAmount.minor());
        record.put("currency", minorAmount.currency());

        outboxEventService.save(commandId, KafkaTopics.TOPIC_PAYMENT_COMMANDS, key, record);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void voidAuthorization(TripId tripId, UUID authorizationId) {
        UUID commandId = UUID.randomUUID();
        String key = tripId.value().toString();

        Schema schema = avroSchemaCatalog.schemaFor("VoidAuthorization");
        GenericRecord record = new GenericData.Record(schema);
        record.put("commandId", commandId.toString());
        record.put("occurredAt", clock.instant().toEpochMilli());
        record.put("tripId", key);
        record.put("authorizationId", authorizationId.toString());
        record.put("reason", "saga_cancelled");

        outboxEventService.save(commandId, KafkaTopics.TOPIC_PAYMENT_COMMANDS, key, record);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void requestMatch(TripId tripId, List<Waypoint> waypoints) {
        UUID commandId = UUID.randomUUID();
        String key = tripId.value().toString();

        Schema schema = avroSchemaCatalog.schemaFor("RequestDriverMatch");
        List<GenericRecord> waypointsRecord = AvroValueConverters.toWaypointRecords(
            schema.getField("waypoints").schema(), waypoints);
        GenericRecord record = new GenericData.Record(schema);
        record.put("commandId", commandId.toString());
        record.put("occurredAt", clock.instant().toEpochMilli());
        record.put("tripId", key);
        record.put("waypoints", waypointsRecord);

        outboxEventService.save(commandId, KafkaTopics.TOPIC_MATCH_COMMANDS, key, record);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void releaseReservation(TripId tripId, UUID driverId) {
        UUID commandId = UUID.randomUUID();
        String key = tripId.value().toString();

        Schema schema = avroSchemaCatalog.schemaFor("ReleaseReservation");
        GenericRecord record = new GenericData.Record(schema);
        record.put("commandId", commandId.toString());
        record.put("occurredAt", clock.instant().toEpochMilli());
        record.put("tripId", key);
        record.put("driverId", driverId.toString());

        outboxEventService.save(commandId, KafkaTopics.TOPIC_MATCH_COMMANDS, key, record);
    }
}
