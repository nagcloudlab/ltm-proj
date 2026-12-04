package com.example.accounts.web;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.accounts.model.Account;
import com.example.accounts.service.AccountService;
import com.example.accounts.web.dto.AccountResponse;
import com.example.accounts.web.dto.FundsMovementRequest;
import com.example.accounts.web.dto.FundsMovementResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 *   GET  /api/v1/accounts                  all accounts
 *   GET  /api/v1/accounts/{accountNumber}  one account (404 if unknown)
 *   POST /api/v1/fund-movements            debit + credit in one transaction (404 / 422 / 409)
 */
@RestController
@RequestMapping(path = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @GetMapping("/accounts")
    public List<AccountResponse> list() {
        return accountService.listAccounts().stream().map(AccountResponse::from).toList();
    }

    @GetMapping("/accounts/{accountNumber}")
    public AccountResponse get(@PathVariable String accountNumber) {
        return AccountResponse.from(accountService.getAccount(accountNumber));
    }

    @PostMapping(path = "/fund-movements", consumes = MediaType.APPLICATION_JSON_VALUE)
    public FundsMovementResponse move(@Valid @RequestBody FundsMovementRequest request) {
        Account[] accounts = accountService.moveFunds(request.fromAccount(), request.toAccount(), request.amount());
        return new FundsMovementResponse(AccountResponse.from(accounts[0]), AccountResponse.from(accounts[1]));
    }
}
