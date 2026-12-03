package com.settlr.dto;

import com.settlr.entity.SessionStatus;
import java.time.Instant;
import java.util.UUID;

public record CreateReconciliationResponse(
    UUID sessionId,
    SessionStatus status,
    Instant createdAt,
    Instant expiresAt,
    int paymentCount,
    int orderCount) {}
