package com.example.ebankbot.credit;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Relevé mensuel tel que renvoyé par l'outil MCP listMyStatements (consultation du statement-service). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record StatementView(Long id, String accountId, String accountType, String period, double openingBalance,
                            double closingBalance, double totalDebits, double totalCredits, int operationCount) {
}
