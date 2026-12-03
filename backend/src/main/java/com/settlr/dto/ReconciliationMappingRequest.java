package com.settlr.dto;

import com.settlr.csv.OrderColumnMapping;
import com.settlr.csv.PaymentColumnMapping;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record ReconciliationMappingRequest(
    @NotNull(message = "payments mapping is required") @Valid PaymentColumnMapping payments,
    @NotNull(message = "orders mapping is required") @Valid OrderColumnMapping orders) {}
