package com.example.accounts.web.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Body of POST /api/v1/fund-movements (called by transfer-service). */
public record FundsMovementRequest(
        @NotBlank @Size(max = 12) String fromAccount,
        @NotBlank @Size(max = 12) String toAccount,
        @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount) {
}
