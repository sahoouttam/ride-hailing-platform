package com.ride.hailing.platform.trip.adapter.outbound.messaging;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.List;
import java.util.Objects;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.Waypoint;

public class AvroValueConverters {
    
    private AvroValueConverters() {
    }

    public static MinorAmount toMinorAmount(Money money) {
        Objects.requireNonNull(money, "money must not be null");
        Currency currency = money.currency();
        int fractionDigits = Math.max(0, currency.getDefaultFractionDigits());
        BigDecimal scaled = money.amount().movePointRight(fractionDigits);
        long minor = scaled.setScale(0, RoundingMode.HALF_UP).longValueExact();
        return new MinorAmount(minor, currency.getCurrencyCode());
    }

    public static Money fromMinorAmount(long minor, String currencyCode) {
        Objects.requireNonNull(currencyCode, "currencyCode must not be null");
        Currency currency = Currency.getInstance(currencyCode);
        int fractionDigits = Math.max(0, currency.getDefaultFractionDigits());
        BigDecimal amount = BigDecimal.valueOf(minor).movePointLeft(fractionDigits);
        return new Money(amount, currency);
    }

    public static List<GenericRecord> toWaypointRecords(Schema waypointsFieldSchema, List<Waypoint> waypoints) {
        Objects.requireNonNull(waypointsFieldSchema, "waypointsFieldSchema must not be null");
        Objects.requireNonNull(waypoints, "waypoints must not be null");
        Schema waypointSchema = waypointsFieldSchema.getElementType();
        return waypoints.stream()
                .map(waypoint -> toWaypointRecord(waypointSchema, waypoint))
                .toList();
    }

    public static GenericRecord toWaypointRecord(Schema waypointSchema, Waypoint waypoint) {
        Schema typeSchema = waypointSchema.getField("type").schema();
        String enumName = waypoint.waypointType().name();

        GenericRecord record = new GenericData.Record(waypointSchema);
        record.put("lat", waypoint.location().latitude());
        record.put("lng", waypoint.location().longitude());
        record.put("sequence", waypoint.sequence());
        record.put("type", new GenericData.EnumSymbol(typeSchema, enumName));
        return record;
    }

    public record MinorAmount(long minor, String currency) {}
}
