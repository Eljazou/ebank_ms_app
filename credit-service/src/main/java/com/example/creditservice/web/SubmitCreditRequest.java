package com.example.creditservice.web;

import java.math.BigDecimal;

public record SubmitCreditRequest(BigDecimal amount, Integer durationMonths) {
}
