package com.settlr.matching;

import java.time.Instant;
import java.util.Objects;

public record Payment(
    int rowNumber,
    Instant paymentDate,
    long amountCentavos,
    String reference,
    String senderName,
    String channel) {

  public Payment {
    Objects.requireNonNull(paymentDate, "paymentDate must not be null");
  }
}
