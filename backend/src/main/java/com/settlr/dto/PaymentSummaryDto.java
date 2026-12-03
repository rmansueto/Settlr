package com.settlr.dto;

import java.time.Instant;

public record PaymentSummaryDto(
    Long id,
    int rowNumber,
    Instant paymentDate,
    long amountCentavos,
    String reference,
    String senderName,
    String channel) {}
