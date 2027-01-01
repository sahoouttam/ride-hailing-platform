package com.ride.hailing.platform.matching.infrastructure.streams;

import java.util.Map;

import org.apache.avro.generic.GenericRecord;
import org.apache.kafka.common.serialization.Serde;

import io.confluent.kafka.serializers.subject.TopicRecordNameStrategy;
import io.confluent.kafka.streams.serdes.avro.GenericAvroSerde;

public class AvroSerdes {
    
    private AvroSerdes() {
    }

    public static Serde<GenericRecord> genericValueSerde(String schemaRegistryUrl) {
        GenericAvroSerde avroSerde = new GenericAvroSerde();
        avroSerde.configure(Map.of("schema.registry.url", schemaRegistryUrl,
            "value.subject.name.strategy", TopicRecordNameStrategy.class.getName()), 
                    false);
        return avroSerde;
    }
}
