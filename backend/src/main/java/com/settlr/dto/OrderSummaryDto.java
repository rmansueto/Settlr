package com.settlr.dto;

import java.time.Instant;

public record OrderSummaryDto(
    Long id,
    int rowNumber,
    String orderId,
    Instant orderDate,
    long amountCentavos,
    String buyerName,
    String expectedReference) {}
