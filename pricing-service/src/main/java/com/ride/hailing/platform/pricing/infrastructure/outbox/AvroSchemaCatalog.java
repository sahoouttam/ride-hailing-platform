package com.ride.hailing.platform.pricing.infrastructure.outbox;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.avro.AvroRuntimeException;
import org.apache.avro.Schema;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.io.DatumReader;
import org.apache.avro.io.DatumWriter;
import org.apache.avro.io.Decoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.io.JsonEncoder;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

@Component
public class AvroSchemaCatalog {
    
    private final Map<String, Schema> schemasByEventType = new ConcurrentHashMap<>();

    public AvroSchemaCatalog() {
        loadSchemas("classpath*:avro/**/*.avsc");
    }

    private void loadSchemas(String pattern) {
        try {
            PathMatchingResourcePatternResolver patternResolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = patternResolver.getResources(pattern);
            Schema.Parser parser = new Schema.Parser();
            for (Resource resource : resources) {
                try (InputStream inputStream = resource.getInputStream()) {
                    Schema schema = parser.parse(inputStream);
                    schemasByEventType.put(schema.getName(), schema);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load Avro schemas from " + pattern, e);
        }
    }

    public Schema schemaFor(String schemaOrEventType) {
        Schema schema = schemasByEventType.get(schemaOrEventType);
        if (schema == null) {
            throw new IllegalArgumentException("Unknown Avro schema/eventType: " + schemaOrEventType);
        }
        return schema;
    }

    public String toAvroJson(GenericRecord record) {
        Objects.requireNonNull(record, "record must not be null");
        Schema schema = record.getSchema();
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            JsonEncoder jsonEncoder = EncoderFactory.get().jsonEncoder(schema, outputStream);
            DatumWriter<GenericRecord> datumWriter = new GenericDatumWriter<>(schema);
            datumWriter.write(record, jsonEncoder); 
            jsonEncoder.flush();
            return outputStream.toString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to encode GenericRecord to Avro JSON", e);
        }
    }

    public GenericRecord fromAvroJson(String eventType, String avroJson) {
        Objects.requireNonNull(avroJson, "avroJson must not be null");
        Schema schema = schemaFor(eventType);
        try {
            DatumReader<GenericRecord> datumReader = new GenericDatumReader<>(schema);
            Decoder decoder = DecoderFactory.get().jsonDecoder(schema, avroJson);
            return datumReader.read(null, decoder);
        } catch (IOException | AvroRuntimeException e) {
            String detail = e.getMessage();
            String message = (detail == null || detail.isBlank())
                ? "Failed to decode Avro JSON for " + eventType
                : "Failed to decode Avro JSON for " + eventType + ": " + detail;
            throw new AvroPayloadException(message, e);
        }
    }
}
