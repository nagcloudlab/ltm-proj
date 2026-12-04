package com.example.web.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Body of POST /api/v1/transfers. */
public record TransferRequest(

        @NotBlank(message = "fromAccount is required")
        @Size(max = 12, message = "fromAccount must be at most 12 characters")
        String fromAccount,

        @NotBlank(message = "toAccount is required")
        @Size(max = 12, message = "toAccount must be at most 12 characters")
        String toAccount,

        @NotNull(message = "amount is required")
        @Positive(message = "amount must be greater than zero")
        @Digits(integer = 17, fraction = 2, message = "amount must have at most 2 decimal places")
        BigDecimal amount) {
}
