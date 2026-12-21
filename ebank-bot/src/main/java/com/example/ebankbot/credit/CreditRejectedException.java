package com.example.ebankbot.credit;

/** Le credit-service a répondu mais refuse l'opération ; le message (en français) peut être montré au client. */
public class CreditRejectedException extends RuntimeException {
    public CreditRejectedException(String message) {
        super(message);
    }
}
