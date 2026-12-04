package com.example.web.page;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Backs the HTML form on /transfer (Thymeleaf th:field needs getters/setters, so not a record). */
@Data
public class TransferForm {

    @NotBlank(message = "From account is required")
    @Size(max = 12, message = "Account number is at most 12 characters")
    private String fromAccount;

    @NotBlank(message = "To account is required")
    @Size(max = 12, message = "Account number is at most 12 characters")
    private String toAccount;

    @NotNull(message = "Amount is required")
    @Positive(message = "Amount must be greater than zero")
    @Digits(integer = 17, fraction = 2, message = "Amount can have at most 2 decimal places")
    private BigDecimal amount;
}
