package com.ride.hailing.platform.matching.infrastructure.config;

import java.time.Clock;
import java.time.Duration;

import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.errors.StreamsUncaughtExceptionHandler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafkaStreams;
import org.springframework.kafka.config.StreamsBuilderFactoryBeanConfigurer;

import com.ride.hailing.platform.matching.adapter.inbound.streams.MatchingTopology;
import com.ride.hailing.platform.matching.domain.model.Distance;
import com.ride.hailing.platform.matching.domain.model.MatchPolicy;
import com.ride.hailing.platform.matching.infrastructure.streams.AvroSerdes;

@Configuration
@EnableKafkaStreams
public class MatchingStreamsConfig {
    
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public MatchPolicy matchPolicy(@Value("${matching.search-radius-km:5}") double radiusKm,
                                   @Value("${matching.driver-staleness-seconds:30}") long stalenessSeconds) {
        return new MatchPolicy(Distance.ofMeters(Math.round(radiusKm * 1000)), Duration.ofSeconds(stalenessSeconds));
    }

    @Bean
    public MatchingTopology matchingTopology(
            MatchPolicy matchPolicy,
            Clock clock,
            @Value("${spring.kafka.properties.schema.registry.url}") String schemaRegistryUrl,
            @Value("${matching.match-timeout-seconds:60}") long matchTimeoutSeconds,
            @Value("${matching.retry-interval-seconds:5}") long retryIntervalSeconds) {
        
        return new MatchingTopology(
            AvroSerdes.genericValueSerde(schemaRegistryUrl), 
            matchPolicy, clock, matchTimeoutSeconds, 
            Duration.ofSeconds(retryIntervalSeconds), true);
    }

    @Autowired
    void defineTopology(StreamsBuilder builder, MatchingTopology matchingTopology) {
        matchingTopology.define(builder);
    }

    @Bean
    public StreamsBuilderFactoryBeanConfigurer streamsFailFastConfigurer() {
        return factoryBean -> factoryBean.setStreamsUncaughtExceptionHandler(
                exception -> StreamsUncaughtExceptionHandler
                    .StreamThreadExceptionResponse.SHUTDOWN_CLIENT);
    }
}
