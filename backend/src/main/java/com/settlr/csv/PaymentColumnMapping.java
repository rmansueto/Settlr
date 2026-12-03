package com.settlr.csv;

import jakarta.validation.constraints.NotBlank;

public record PaymentColumnMapping(
    @NotBlank(message = "paymentDate column mapping is required") String paymentDate,
    @NotBlank(message = "amount column mapping is required") String amount,
    String reference,
    String senderName,
    String channel) {}
