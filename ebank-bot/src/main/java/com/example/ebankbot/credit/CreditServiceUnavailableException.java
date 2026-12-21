package com.example.ebankbot.credit;

/** Le credit-service (ou Keycloak) ne répond pas : connexion refusée, délai dépassé, erreur d'authentification. */
public class CreditServiceUnavailableException extends RuntimeException {
    public CreditServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
