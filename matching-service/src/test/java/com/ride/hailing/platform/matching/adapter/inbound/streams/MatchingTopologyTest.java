package com.ride.hailing.platform.matching.adapter.inbound.streams;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

import org.apache.avro.Schema;
import org.apache.avro.SchemaBuilder;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.StreamsConfig;
import org.apache.kafka.streams.TestInputTopic;
import org.apache.kafka.streams.TestOutputTopic;
import org.apache.kafka.streams.TopologyTestDriver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.ride.hailing.platform.matching.application.fake.MutableClock;
import com.ride.hailing.platform.matching.domain.model.Distance;
import com.ride.hailing.platform.matching.domain.model.MatchPolicy;
import com.ride.hailing.platform.matching.infrastructure.config.KafkaTopics;
import com.ride.hailing.platform.matching.infrastructure.streams.AvroSerdes;

import io.confluent.kafka.schemaregistry.testutil.MockSchemaRegistry;

import static org.assertj.core.api.Assertions.assertThat;

public class MatchingTopologyTest {
    
    private static final String SCOPE = "matching-topology-test";
    private static final Instant START = Instant.parse("2027-01-01T10:00:00Z");
    private static final Duration RETRY_INTERVAL = Duration.ofSeconds(5);

    private static final Schema WAYPOINT = SchemaBuilder.record("Waypoint").namespace("test")
            .fields().requiredDouble("lat").requiredDouble("lng").requiredInt("sequence").endRecord();
    private static final Schema REQUEST_DRIVER_MATCH = SchemaBuilder.record("RequestDriverMatch").namespace("test")
            .fields().requiredString("commandId").requiredString("tripId")
            .name("waypoints").type().array().items(WAYPOINT).noDefault().endRecord();
    private static final Schema RELEASE_RESERVATION = SchemaBuilder.record("ReleaseReservation").namespace("test")
            .fields().requiredString("commandId").requiredString("tripId").requiredString("driverId").endRecord();
    private static final Schema DRIVER_LOCATION = SchemaBuilder.record("DriverLocationUpdated").namespace("test")
            .fields().requiredString("eventId").requiredLong("occurredAt").requiredString("driverId")
            .requiredDouble("lat").requiredDouble("lng").endRecord();
    private static final Schema DRIVER_ENDED_TRIP = SchemaBuilder.record("DriverEndedTrip").namespace("test")
            .fields().requiredString("eventId").requiredString("tripId").requiredString("driverId").endRecord();

    @TempDir
    Path stateDir;

    private final UUID driver1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID driver2 = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private final UUID tripA = UUID.randomUUID();
    private final UUID tripB = UUID.randomUUID();

    private MutableClock clock;
    private TopologyTestDriver driver;
    private TestInputTopic<String, GenericRecord> commands;
    private TestInputTopic<String, GenericRecord> locations;
    private TestInputTopic<String, GenericRecord> driverEvents;
    private TestOutputTopic<String, GenericRecord> results;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(START);
        Serde<GenericRecord> serde = AvroSerdes.genericValueSerde("mock://" + SCOPE);

        StreamsBuilder builder = new StreamsBuilder();
        new MatchingTopology(serde,
                new MatchPolicy(Distance.ofMeters(5_000), Duration.ofSeconds(30)),
                clock, 60, RETRY_INTERVAL, false).define(builder);

        Properties props = new Properties();
        props.put(StreamsConfig.APPLICATION_ID_CONFIG, "matching-topology-test");
        props.put(StreamsConfig.BOOTSTRAP_SERVERS_CONFIG, "dummy:9092");
        props.put(StreamsConfig.STATE_DIR_CONFIG, stateDir.toString());
        driver = new TopologyTestDriver(builder.build(), props, START);

        commands = driver.createInputTopic(KafkaTopics.TOPIC_MATCH_COMMANDS,
                Serdes.String().serializer(), serde.serializer());
        locations = driver.createInputTopic(KafkaTopics.TOPIC_DRIVER_LOCATIONS,
                Serdes.String().serializer(), serde.serializer());
        driverEvents = driver.createInputTopic(KafkaTopics.TOPIC_DRIVER_EVENTS,
                Serdes.String().serializer(), serde.serializer());
        results = driver.createOutputTopic(KafkaTopics.TOPIC_MATCH_RESULTS,
                Serdes.String().deserializer(), serde.deserializer());
    }

    @AfterEach
    void tearDown() {
        try {
            driver.close();
        } catch (RuntimeException ignored) {
        }
        MockSchemaRegistry.dropScope(SCOPE);
    }

    private void advance(Duration duration) {
        clock.advance(duration);
        driver.advanceWallClockTime(duration);
    }

    private void driverAt(UUID driverId, double lat, double lng) {
        GenericRecord record = new GenericData.Record(DRIVER_LOCATION);
        record.put("eventId", UUID.randomUUID().toString());
        record.put("occurredAt", clock.millis());
        record.put("driverId", driverId.toString());
        record.put("lat", lat);
        record.put("lng", lng);
        locations.pipeInput(driverId.toString(), record);
    }

    private void requestMatch(UUID commandId, UUID tripId) {
        GenericRecord waypoint = new GenericData.Record(WAYPOINT);
        waypoint.put("lat", 12.9716);
        waypoint.put("lng", 77.5946);
        waypoint.put("sequence", 0);
        GenericRecord record = new GenericData.Record(REQUEST_DRIVER_MATCH);
        record.put("commandId", commandId.toString());
        record.put("tripId", tripId.toString());
        record.put("waypoints", List.of(waypoint));
        commands.pipeInput(tripId.toString(), record);
    }

    private void requestMatch(UUID tripId) {
        requestMatch(UUID.randomUUID(), tripId);
    }

    private void release(UUID tripId, UUID driverId) {
        GenericRecord record = new GenericData.Record(RELEASE_RESERVATION);
        record.put("commandId", UUID.randomUUID().toString());
        record.put("tripId", tripId.toString());
        record.put("driverId", driverId.toString());
        commands.pipeInput(tripId.toString(), record);
    }

    private void driverEndedTrip(UUID tripId, UUID driverId) {
        GenericRecord record = new GenericData.Record(DRIVER_ENDED_TRIP);
        record.put("eventId", UUID.randomUUID().toString());
        record.put("tripId", tripId.toString());
        record.put("driverId", driverId.toString());
        driverEvents.pipeInput(tripId.toString(), record);
    }

    private static String field(GenericRecord record, String name) {
        return record.get(name).toString();
    }

    @Test
    void matchesTheNearestDriver() {
        driverAt(driver1, 12.9800, 77.6000);   
        driverAt(driver2, 12.9726, 77.5946);   

        requestMatch(tripA);

        List<KeyValue<String,GenericRecord>> records = results.readKeyValuesToList();
        assertThat(records).hasSize(1);
        assertThat(records.get(0).key).isEqualTo(tripA.toString());
        GenericRecord event = records.get(0).value;
        assertThat(event.getSchema().getName()).isEqualTo("DriverReserved");
        assertThat(field(event, "tripId")).isEqualTo(tripA.toString());
        assertThat(field(event, "driverId")).isEqualTo(driver2.toString());
    }

    @Test
    void duplicateCommandProducesOneResult() {
        driverAt(driver1, 12.9726, 77.5946);
        UUID commandId = UUID.randomUUID();

        requestMatch(commandId, tripA);
        requestMatch(commandId, tripA);

        assertThat(results.readValuesToList()).hasSize(1);
    }

    @Test
    void waitsForADriverAndMatchesOnRetry() {
        requestMatch(tripA);
        assertThat(results.isEmpty()).isTrue();

        driverAt(driver1, 12.9726, 77.5946);
        advance(RETRY_INTERVAL);

        List<GenericRecord> records = results.readValuesToList();
        assertThat(records).hasSize(1);
        assertThat(records.get(0).getSchema().getName()).isEqualTo("DriverReserved");
        assertThat(field(records.get(0), "driverId")).isEqualTo(driver1.toString());
    }

    @Test
    void failsTheMatchAfterTheTimeout() {
        requestMatch(tripA);

        advance(Duration.ofSeconds(60));

        List<GenericRecord> events = results.readValuesToList();
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getSchema().getName()).isEqualTo("MatchFailed");
        assertThat(field(events.get(0), "tripId")).isEqualTo(tripA.toString());
        assertThat(field(events.get(0), "reason")).isEqualTo("NO_DRIVER_AVAILABLE");
    }

    @Test
    void rematchAfterReleaseSkipsTheDriverWhoRejected() {
        driverAt(driver1, 12.9726, 77.5946);   // nearest
        driverAt(driver2, 12.9800, 77.6000);
        requestMatch(tripA);

        release(tripA, driver1);
        requestMatch(tripA);

        List<GenericRecord> events = results.readValuesToList();
        assertThat(events).hasSize(2);
        assertThat(field(events.get(0), "driverId")).isEqualTo(driver1.toString());
        assertThat(field(events.get(1), "driverId")).isEqualTo(driver2.toString());
    }

    @Test
    void aBusyDriverIsNotGivenToASecondTrip() {
        driverAt(driver1, 12.9726, 77.5946);

        requestMatch(tripA);
        requestMatch(tripB);

        List<GenericRecord> events = results.readValuesToList();
        assertThat(events).hasSize(1);
        assertThat(field(events.get(0), "tripId")).isEqualTo(tripA.toString());
    }

    @Test
    void endingATripFreesTheDriver() {
        driverAt(driver1, 12.9726, 77.5946);
        requestMatch(tripA);

        driverEndedTrip(tripA, driver1);
        requestMatch(tripB);

        List<GenericRecord> events = results.readValuesToList();
        assertThat(events).hasSize(2);
        assertThat(field(events.get(1), "tripId")).isEqualTo(tripB.toString());
        assertThat(field(events.get(1), "driverId")).isEqualTo(driver1.toString());
    }

    @Test
    void aMalformedMessageDoesNotStopTheStream() {
        driverAt(driver1, 12.9726, 77.5946);
        GenericRecord bad = new GenericData.Record(RELEASE_RESERVATION);
        bad.put("commandId", "not-a-uuid");
        bad.put("tripId", tripA.toString());
        bad.put("driverId", driver1.toString());
        commands.pipeInput(tripA.toString(), bad);

        requestMatch(tripA);

        assertThat(results.readValuesToList()).hasSize(1);
    }
}
