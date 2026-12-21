package com.example.ebankbot.credit;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Outils locaux donnés au LLM pour les conversations Telegram.
 * L'id du chat vient du ToolContext rempli par le bot, jamais du modèle. Aucun de ces outils
 * n'envoie de demande : prepareCreditRequest ne fait qu'enregistrer un brouillon, et la confirmation
 * (OUI) est traitée par {@link CreditConversation}, hors du LLM. Les résultats partent tels quels
 * au client (returnDirect) pour que le récapitulatif ne soit pas reformulé.
 */
@Component
public class CreditTools {

    public static final String CHAT_ID = "telegramChatId";

    private final CreditConversation conversation;

    public CreditTools(CreditConversation conversation) {
        this.conversation = conversation;
    }

    @Tool(description = """
            Prépare une demande de crédit quand le client exprime ce souhait avec un montant et une durée.
            N'envoie rien : renvoie un récapitulatif que le client doit confirmer en répondant OUI.
            Si le montant ou la durée manque, ne l'invente pas : demande-le au client.""", returnDirect = true)
    public String prepareCreditRequest(
            @ToolParam(description = "Montant demandé en MAD (dirhams)") BigDecimal amount,
            @ToolParam(description = "Durée de remboursement en mois") int durationMonths,
            ToolContext toolContext) {
        String chatId = chatId(toolContext);
        if (chatId == null) return "Les demandes de crédit se font depuis le bot Telegram E-Bank.";
        return conversation.prepare(chatId, amount, durationMonths);
    }

    @Tool(description = "Liste les demandes de crédit du client connecté et leur statut.", returnDirect = true)
    public String myCreditRequests(ToolContext toolContext) {
        String chatId = chatId(toolContext);
        if (chatId == null) return "Le suivi des demandes de crédit se fait depuis le bot Telegram E-Bank.";
        return conversation.myRequests(chatId);
    }

    private static String chatId(ToolContext toolContext) {
        Object value = toolContext == null ? null : toolContext.getContext().get(CHAT_ID);
        return value == null ? null : value.toString();
    }
}
