package com.example.creditservice.service;

import java.math.BigDecimal;

/** Règles de validation communes aux deux canaux de dépôt. */
public final class CreditTerms {

    public static final BigDecimal MIN_AMOUNT = new BigDecimal("1000");
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000");
    public static final int MIN_DURATION = 6;
    public static final int MAX_DURATION = 360;

    private CreditTerms() {
    }

    public static void validate(BigDecimal amount, Integer durationMonths) {
        if (amount == null || amount.compareTo(MIN_AMOUNT) < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new InvalidRequestException("Le montant doit être compris entre 1 000 et 1 000 000 MAD");
        }
        if (amount.scale() > 2) {
            throw new InvalidRequestException("Le montant accepte au plus deux décimales");
        }
        if (durationMonths == null || durationMonths < MIN_DURATION || durationMonths > MAX_DURATION) {
            throw new InvalidRequestException("La durée doit être comprise entre 6 et 360 mois");
        }
    }
}
