package com.example.creditservice.mcp;

import com.example.creditservice.domain.Channel;
import com.example.creditservice.domain.Owner;
import com.example.creditservice.service.CreditRequestService;
import com.example.creditservice.service.InvalidRequestException;
import com.example.creditservice.service.TelegramLinkService;
import com.example.creditservice.statements.StatementClient;
import com.example.creditservice.statements.StatementClient.StatementSummary;
import com.example.creditservice.web.CreditRequestDto;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Outils MCP utilisés par le chatbot Telegram (endpoint /mcp, rôle BOT obligatoire).
 * L'identité du client est toujours retrouvée à partir du lien Telegram enregistré ici :
 * le bot ne transmet que l'identifiant du chat, jamais un utilisateur.
 */
@Component
public class CreditMcpTools {

    private final TelegramLinkService links;
    private final CreditRequestService credits;
    private final StatementClient statements;

    public CreditMcpTools(TelegramLinkService links, CreditRequestService credits, StatementClient statements) {
        this.links = links;
        this.credits = credits;
        this.statements = statements;
    }

    public record LinkedIdentity(String username, String fullName) {
    }

    @McpTool(name = "linkTelegramAccount",
            description = "Lie un chat Telegram au compte E-Bank qui a généré le code de liaison (code à usage unique)")
    public LinkedIdentity linkTelegramAccount(
            @McpToolParam(description = "Code de liaison affiché dans l'espace E-Bank") String linkCode,
            @McpToolParam(description = "Identifiant du chat Telegram") String telegramChatId) {
        Owner owner = links.link(linkCode, telegramChatId).getOwner();
        return new LinkedIdentity(owner.username(), owner.fullName());
    }

    @McpTool(name = "getLinkedIdentity", description = "Renvoie le client E-Bank lié à un chat Telegram")
    public LinkedIdentity getLinkedIdentity(
            @McpToolParam(description = "Identifiant du chat Telegram") String telegramChatId) {
        Owner owner = links.resolve(telegramChatId);
        return new LinkedIdentity(owner.username(), owner.fullName());
    }

    @McpTool(name = "submitCreditRequest",
            description = "Dépose une demande de crédit confirmée par le client lié au chat Telegram ; renvoie sa référence")
    public CreditRequestDto submitCreditRequest(
            @McpToolParam(description = "Identifiant du chat Telegram") String telegramChatId,
            @McpToolParam(description = "Montant en MAD (1 000 à 1 000 000)") BigDecimal amount,
            @McpToolParam(description = "Durée en mois (6 à 360)") Integer durationMonths) {
        Owner owner = links.resolve(telegramChatId);
        return CreditRequestDto.from(credits.submit(owner, amount, durationMonths, Channel.TELEGRAM));
    }

    @McpTool(name = "listMyCreditRequests",
            description = "Liste les demandes de crédit du client lié au chat Telegram, avec leur statut")
    public List<CreditRequestDto> listMyCreditRequests(
            @McpToolParam(description = "Identifiant du chat Telegram") String telegramChatId) {
        Owner owner = links.resolve(telegramChatId);
        return credits.findMine(owner.id()).stream().map(CreditRequestDto::from).toList();
    }

    @McpTool(name = "listMyStatements",
            description = "Liste les relevés bancaires mensuels du client lié au chat Telegram (consultation du statement-service)")
    public List<StatementSummary> listMyStatements(
            @McpToolParam(description = "Identifiant du chat Telegram") String telegramChatId) {
        Owner owner = links.resolve(telegramChatId);
        if (owner.email() == null) {
            throw new InvalidRequestException("Votre lien Telegram date d'avant les relevés : générez un nouveau code "
                    + "sur la page « Lier Telegram » puis renvoyez /lier CODE.");
        }
        return statements.statementsOf(owner.email());
    }
}
