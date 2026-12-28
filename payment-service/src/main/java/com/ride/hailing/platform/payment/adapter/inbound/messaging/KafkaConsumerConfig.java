package com.ride.hailing.platform.payment.adapter.inbound.messaging;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.avro.generic.GenericRecord;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.kafka.support.serializer.DeserializationException;

import com.ride.hailing.platform.payment.domain.exception.InvalidPaymentStateException;
import com.ride.hailing.platform.payment.domain.exception.PaymentNotFoundException;

import io.confluent.kafka.serializers.KafkaAvroSerializer;
import io.confluent.kafka.serializers.subject.TopicRecordNameStrategy;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Configuration
public class KafkaConsumerConfig {

    private static final String DLT_SUFFIX = ".DLT";

    @Bean
    DeadLetterPublishingRecoverer deadLetterPublishingRecoverer(KafkaProperties kafkaProperties,
                                                                ObjectProvider<SslBundles> sslBundles) {
        SslBundles bundles = sslBundles.getIfAvailable();
        Map<String, Object> base = kafkaProperties.buildProducerProperties(bundles);

        Map<String, Object> bytesProps = new HashMap<>(base);
        bytesProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        bytesProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class);
        DefaultKafkaProducerFactory<String, byte[]> bytesFactory =
                new DefaultKafkaProducerFactory<>(bytesProps);
        KafkaTemplate<String, byte[]> bytesTemplate = new KafkaTemplate<>(bytesFactory);

        Map<String, Object> avroProps = new HashMap<>(base);
        avroProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        avroProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, KafkaAvroSerializer.class);
        avroProps.put("value.subject.name.strategy", TopicRecordNameStrategy.class.getName());
        avroProps.put("auto.register.schemas", true);
        avroProps.put("use.latest.version", false);
        DefaultKafkaProducerFactory<String, GenericRecord> avroFactory =
                new DefaultKafkaProducerFactory<>(avroProps);
        KafkaTemplate<String, GenericRecord> avroTemplate = new KafkaTemplate<>(avroFactory);

        Map<Class<?>, KafkaOperations<?, ?>> templates = new LinkedHashMap<>();
        templates.put(byte[].class, bytesTemplate);
        templates.put(GenericRecord.class, avroTemplate);

        return new DeadLetterPublishingRecoverer(templates, (record, ex) -> {
            log.error(
                "Routing record from topic={} partition={} offset={} to DLT due to {}",
                record.topic(), record.partition(), record.offset(), 
                ex.getClass().getSimpleName(), ex);
            return new TopicPartition(record.topic() + DLT_SUFFIX, -1);
        });
    }

    @Bean
    DefaultErrorHandler kafkaErrorHandler(DeadLetterPublishingRecoverer recoverer) {
        ExponentialBackOffWithMaxRetries exponentialBackOff = new ExponentialBackOffWithMaxRetries(3);
        exponentialBackOff.setInitialInterval(1000L);
        exponentialBackOff.setMultiplier(2.0);
        exponentialBackOff.setMaxInterval(10000L);

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(recoverer, exponentialBackOff);
        errorHandler.addNotRetryableExceptions(
                InvalidInboundMessageException.class,
                DeserializationException.class,
                PaymentNotFoundException.class,
                InvalidPaymentStateException.class
        );
        errorHandler.setCommitRecovered(true);
        return errorHandler;
    }
}