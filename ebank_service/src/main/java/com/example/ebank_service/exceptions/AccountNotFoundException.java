package com.example.ebank_service.exceptions;

public class AccountNotFoundException extends RuntimeException {
    public AccountNotFoundException(String accountId) {
        super("Compte introuvable : " + accountId);
    }
}
