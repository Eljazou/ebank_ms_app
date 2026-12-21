package com.example.ebank_service.exceptions;

import java.util.Locale;

public class InsufficientBalanceException extends RuntimeException {
    public InsufficientBalanceException(String accountId, double balance, double amount) {
        super(String.format(Locale.ROOT, "Insufficient balance on account %s: balance %.2f, debit %.2f",
                accountId, balance, amount));
    }
}
