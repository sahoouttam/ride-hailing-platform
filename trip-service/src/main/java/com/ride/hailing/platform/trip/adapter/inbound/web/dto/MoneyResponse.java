package com.ride.hailing.platform.trip.adapter.inbound.web.dto;

import java.math.BigDecimal;

public record MoneyResponse(
        BigDecimal amount,
        String currency
) {}