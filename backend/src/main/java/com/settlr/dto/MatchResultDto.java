package com.settlr.dto;

import com.settlr.matching.MatchStatus;
import java.math.BigDecimal;

public record MatchResultDto(
    Long id,
    MatchStatus status,
    BigDecimal confidence,
    String reason,
    boolean resolved,
    String resolutionNote,
    PaymentSummaryDto payment,
    OrderSummaryDto order) {}
