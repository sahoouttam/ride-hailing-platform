package com.ride.hailing.platform.trip.adapter.inbound.messaging;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration;
import org.springframework.boot.autoconfigure.ssl.SslAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.ride.hailing.platform.trip.application.port.inbound.TripSagaUseCase;
import com.ride.hailing.platform.trip.domain.model.TripId;
import com.ride.hailing.platform.trip.infrastructure.config.KafkaTopics;
import com.ride.hailing.platform.trip.infrastructure.outbox.AvroSchemaCatalog;

import io.confluent.kafka.serializers.KafkaAvroDeserializer;
import io.confluent.kafka.serializers.KafkaAvroSerializer;
import io.confluent.kafka.serializers.subject.TopicRecordNameStrategy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@SpringBootTest(
        classes = {TripSagaListener.class, TripSagaMessageHandler.class, KafkaConsumerConfig.class},
        properties = {
                "spring.kafka.properties.schema.registry.url=" + TripSagaListenerKafkaTest.REGISTRY_URL,
                "spring.kafka.consumer.group-id=trip-service-test",
                "spring.kafka.producer.properties.schema.registry.url=" + TripSagaListenerKafkaTest.REGISTRY_URL
        })
@ImportAutoConfiguration({KafkaAutoConfiguration.class, SslAutoConfiguration.class})
@EmbeddedKafka(
        partitions = 1,
        bootstrapServersProperty = "spring.kafka.bootstrap-servers",
        topics = {
                KafkaTopics.TOPIC_FARE_EVENTS,
                KafkaTopics.TOPIC_PAYMENT_EVENTS,
                KafkaTopics.TOPIC_MATCH_RESULTS,
                KafkaTopics.TOPIC_DRIVER_EVENTS,
                KafkaTopics.TOPIC_PAYMENT_EVENTS + ".DLT"
        })
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class TripSagaListenerKafkaTest {

    static final String REGISTRY_URL = "mock://trip-saga-test";

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    @MockitoBean
    private TripSagaUseCase tripSagaUseCase;

    private final AvroSchemaCatalog avroSchemaCatalog = new AvroSchemaCatalog();

    private DefaultKafkaProducerFactory<String, GenericRecord> producerFactory;
    private KafkaTemplate<String, GenericRecord> avroProducer;

    @BeforeAll
    void setUpProducer() {
        Map<String, Object> props = KafkaTestUtils.producerProps(embeddedKafka);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, KafkaAvroSerializer.class);
        props.put("schema.registry.url", REGISTRY_URL);
        props.put("value.subject.name.strategy", TopicRecordNameStrategy.class.getName());
        props.put("auto.register.schemas", true);
        producerFactory = new DefaultKafkaProducerFactory<>(props);
        avroProducer = new KafkaTemplate<>(producerFactory);
    }

    @AfterAll
    void tearDownProducer() {
        if (producerFactory != null) {
            producerFactory.destroy();
        }
    }

    @Test
    void paymentAuthorizedMessageReachesSagaUseCase() throws Exception {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        UUID authorizationId = UUID.randomUUID();

        Schema schema = avroSchemaCatalog.schemaFor("PaymentAuthorized");
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId.toString());
        record.put("occurredAt", System.currentTimeMillis());
        record.put("tripId", tripId.value().toString());
        record.put("authorizationId", authorizationId.toString());

        avroProducer.send(KafkaTopics.TOPIC_PAYMENT_EVENTS, tripId.value().toString(), record)
                .get(10, TimeUnit.SECONDS);
        avroProducer.flush();

        await().atMost(15, TimeUnit.SECONDS).untilAsserted(() ->
                verify(tripSagaUseCase).onPaymentAuthorized(eventId, tripId, authorizationId));
    }

    @Test
    void unsupportedMessageGoesToDeadLetterTopicWithoutCallingSaga() throws Exception {
        Map<String, Object> dltProps = KafkaTestUtils.consumerProps("dlt-test-group", "true", embeddedKafka);
        dltProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        dltProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        dltProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class);

        ConsumerRecord<String, byte[]> deadRecord;
        try (Consumer<String, byte[]> consumer =
                     new DefaultKafkaConsumerFactory<String, byte[]>(dltProps).createConsumer()) {
            embeddedKafka.consumeFromAnEmbeddedTopic(consumer, KafkaTopics.TOPIC_PAYMENT_EVENTS + ".DLT");

            Schema unknown = Schema.createRecord("UnknownEvent", null, "com.example", false);
            unknown.setFields(List.of(
                    new Schema.Field("payload", Schema.create(Schema.Type.STRING), null, null)));
            GenericRecord record = new GenericData.Record(unknown);
            record.put("payload", "x");

            avroProducer.send(KafkaTopics.TOPIC_PAYMENT_EVENTS, "poison", record)
                    .get(10, TimeUnit.SECONDS);
            avroProducer.flush();

            deadRecord = KafkaTestUtils.getSingleRecord(
                    consumer, KafkaTopics.TOPIC_PAYMENT_EVENTS + ".DLT", Duration.ofSeconds(20));
        }

        assertThat(deadRecord.key()).isEqualTo("poison");
        assertThat(deadRecord.value()).isNotNull();

        Map<String, Object> avroProps = KafkaTestUtils.consumerProps("dlt-decode-group", "true", embeddedKafka);
        avroProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        avroProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        avroProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, KafkaAvroDeserializer.class);
        avroProps.put("schema.registry.url", REGISTRY_URL);
        avroProps.put("specific.avro.reader", false);

        try (KafkaAvroDeserializer deserializer = new KafkaAvroDeserializer()) {
            deserializer.configure(avroProps, false);
            GenericRecord decoded = (GenericRecord) deserializer.deserialize(
                    KafkaTopics.TOPIC_PAYMENT_EVENTS + ".DLT", deadRecord.value());
            assertThat(decoded.getSchema().getName()).isEqualTo("UnknownEvent");
        }

        verifyNoInteractions(tripSagaUseCase);
    }
}