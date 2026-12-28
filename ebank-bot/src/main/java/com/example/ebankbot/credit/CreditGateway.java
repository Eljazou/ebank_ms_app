package com.example.ebankbot.credit;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Accès aux outils MCP du credit-service. L'identité du client n'est jamais envoyée :
 * le credit-service la retrouve à partir du lien enregistré pour ce chat Telegram.
 *
 * Toutes les méthodes lèvent {@link CreditServiceUnavailableException} si le service ne répond pas,
 * et {@link CreditRejectedException} si le service refuse l'opération (message en français).
 */
public interface CreditGateway {

    /** Consomme le code généré dans Angular et lie ce chat. Renvoie le nom de l'utilisateur lié. */
    String linkTelegramAccount(String linkCode, String telegramChatId);

    /** Nom de l'utilisateur lié à ce chat, vide si le chat n'est pas lié. */
    Optional<String> linkedIdentity(String telegramChatId);

    CreditRequestView submitCreditRequest(String telegramChatId, BigDecimal amount, int durationMonths);

    List<CreditRequestView> listMyCreditRequests(String telegramChatId);

    /** Relevés mensuels du client lié à ce chat (le credit-service consulte le statement-service). */
    List<StatementView> listMyStatements(String telegramChatId);
}
