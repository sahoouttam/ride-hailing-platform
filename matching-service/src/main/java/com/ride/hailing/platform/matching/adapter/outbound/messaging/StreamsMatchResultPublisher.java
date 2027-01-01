package com.ride.hailing.platform.matching.adapter.outbound.messaging;

import java.util.UUID;

import org.apache.avro.generic.GenericRecord;
import org.apache.kafka.streams.processor.api.ProcessorContext;
import org.apache.kafka.streams.processor.api.Record;

import com.ride.hailing.platform.matching.application.port.outbound.MatchResultPublisherPort;
import com.ride.hailing.platform.matching.domain.event.MatchingEvent;

public class StreamsMatchResultPublisher implements MatchResultPublisherPort {

    private final ProcessorContext<String, GenericRecord> processorContext;
    private final MatchingEventAvroMapper avroMapper;
    
    public StreamsMatchResultPublisher(ProcessorContext<String, GenericRecord> processorContext,
                                MatchingEventAvroMapper avroMapper) {
        this.processorContext = processorContext;
        this.avroMapper = avroMapper;
    }

    @Override
    public void publish(MatchingEvent event) {
        GenericRecord record = avroMapper.toRecord(UUID.randomUUID(), event);
        processorContext.forward(new Record<>(event.getTripId().toString(), 
                record, event.getOccurredAt().toEpochMilli()));
    }  
}
