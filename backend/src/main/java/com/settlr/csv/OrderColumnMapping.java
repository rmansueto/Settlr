package com.settlr.csv;

import jakarta.validation.constraints.NotBlank;

public record OrderColumnMapping(
    @NotBlank(message = "orderId column mapping is required") String orderId,
    @NotBlank(message = "orderDate column mapping is required") String orderDate,
    @NotBlank(message = "amount column mapping is required") String amount,
    String buyerName,
    String expectedReference) {}
