package com.ride.hailing.platform.trip.adapter.outbound.messaging;

import com.ride.hailing.platform.trip.domain.model.Money;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AvroValueConvertersTest {

    @Test
    void toMinorAmount_respectsCurrencyDefaultFractionDigits() {
        AvroValueConverters.MinorAmount inr = AvroValueConverters.toMinorAmount(
            Money.of("31.75", "INR"));
        assertThat(inr.minor()).isEqualTo(3175L);
        assertThat(inr.currency()).isEqualTo("INR");

        AvroValueConverters.MinorAmount jpy = AvroValueConverters.toMinorAmount(
                Money.of("1500", "JPY"));
        assertThat(jpy.minor()).isEqualTo(1500L);
        assertThat(jpy.currency()).isEqualTo("JPY");

        AvroValueConverters.MinorAmount kwd = AvroValueConverters.toMinorAmount(
                Money.of("1.500", "KWD")
        );
        assertThat(kwd.minor()).isEqualTo(1500L);
        assertThat(kwd.currency()).isEqualTo("KWD");
    }
}