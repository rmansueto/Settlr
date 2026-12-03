package com.settlr.matching;

import java.time.Instant;
import java.util.Objects;

public record Order(
    int rowNumber,
    String orderId,
    Instant orderDate,
    long amountCentavos,
    String buyerName,
    String expectedReference) {

  public Order {
    Objects.requireNonNull(orderId, "orderId must not be null");
    Objects.requireNonNull(orderDate, "orderDate must not be null");
  }
}
