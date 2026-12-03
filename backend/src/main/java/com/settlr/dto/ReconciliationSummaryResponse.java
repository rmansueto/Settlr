package com.settlr.dto;

import com.settlr.entity.SessionStatus;
import java.time.Instant;
import java.util.UUID;

public record ReconciliationSummaryResponse(
    UUID id,
    Instant createdAt,
    Instant expiresAt,
    SessionStatus status,
    int paymentCount,
    int orderCount,
    long matchedCount,
    long needsReviewCount,
    long amountMismatchCount,
    long duplicatePaymentCount,
    long unpaidOrderCount,
    long unknownPaymentCount,
    long resolvedCount,
    long unresolvedExceptionCount,
    long expectedTotalCentavos,
    long receivedTotalCentavos,
    long matchedTotalCentavos,
    long varianceCentavos) {}
