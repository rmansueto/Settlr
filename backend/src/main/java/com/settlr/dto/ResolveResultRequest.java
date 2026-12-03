package com.settlr.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ResolveResultRequest(
    @NotNull(message = "resolved flag is required") Boolean resolved,
    @Size(max = 1000, message = "resolutionNote must be at most 1000 characters")
        String resolutionNote) {}
