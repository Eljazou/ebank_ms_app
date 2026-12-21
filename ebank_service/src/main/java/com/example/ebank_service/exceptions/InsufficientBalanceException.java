package com.example.ebank_service.exceptions;

import java.util.Locale;

public class InsufficientBalanceException extends RuntimeException {
    public InsufficientBalanceException(String accountId, double balance, double amount) {
        super(String.format(Locale.ROOT, "Solde insuffisant sur le compte %s : solde %.2f, débit %.2f",
                accountId, balance, amount));
    }
}
