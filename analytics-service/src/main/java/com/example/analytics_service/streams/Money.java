package com.example.analytics_service.streams;

/** Amounts are kept to the cent so that summing doubles does not leak floating-point noise. */
public final class Money {

    private Money() {
    }

    public static double cents(double amount) {
        return Math.round(amount * 100) / 100.0;
    }
}
