package com.example.accounts.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.accounts.exception.AccountNotFoundException;
import com.example.accounts.exception.InsufficientBalanceException;
import com.example.accounts.exception.InvalidTransferException;
import com.example.accounts.model.Account;
import com.example.accounts.repository.AccountRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;

    @Transactional(readOnly = true)
    public Account getAccount(String accountNumber) {
        return accountRepository.findById(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
    }

    @Transactional(readOnly = true)
    public List<Account> listAccounts() {
        return accountRepository.findAll(Sort.by("accountNumber"));
    }

    /**
     * Debits one account and credits the other in ONE database transaction:
     * either both balances change or neither does.
     */
    @Transactional
    public Account[] moveFunds(String fromAccount, String toAccount, BigDecimal amount) {
        log.info("Moving funds: amount={} from={} to={}", amount, fromAccount, toAccount);
        if (fromAccount.equals(toAccount)) {
            throw new InvalidTransferException("fromAccount and toAccount must be different");
        }

        // Lock both rows, always lowest account number first, so two opposite
        // transfers (123->456 and 456->123) can never deadlock each other.
        boolean fromFirst = fromAccount.compareTo(toAccount) < 0;
        Account first = lock(fromFirst ? fromAccount : toAccount);
        Account second = lock(fromFirst ? toAccount : fromAccount);
        Account from = fromFirst ? first : second;
        Account to = fromFirst ? second : first;

        if (from.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException(fromAccount);
        }
        from.debit(amount);
        to.credit(amount);
        log.info("Funds moved: amount={} from={} (balance {}) to={} (balance {})",
                amount, fromAccount, from.getBalance(), toAccount, to.getBalance());
        return new Account[] {from, to};
    }

    private Account lock(String accountNumber) {
        return accountRepository.findByIdForUpdate(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
    }
}
