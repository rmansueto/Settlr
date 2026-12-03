package com.settlr.matching;

import java.math.BigDecimal;
import java.util.Objects;

public record MatchResult(
    Payment payment, Order order, MatchStatus status, BigDecimal confidence, String reason) {

  public MatchResult {
    Objects.requireNonNull(status, "status must not be null");
    Objects.requireNonNull(confidence, "confidence must not be null");
    Objects.requireNonNull(reason, "reason must not be null");
  }
}
