package com.example.client;

import java.math.BigDecimal;

/** An account as accounts-service returns it. */
public record AccountInfo(String accountNumber, BigDecimal balance) {
}
