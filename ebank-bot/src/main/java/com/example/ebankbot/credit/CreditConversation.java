package com.example.ebankbot.credit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Parcours de demande de crédit sur Telegram, entièrement déterministe (le LLM n'y décide rien) :
 * montant → durée → récapitulatif → OUI explicite → appel MCP submitCreditRequest.
 *
 * Un brouillon par chat, en mémoire, expiré après 10 minutes. Seule la réponse OUI/CONFIRMER
 * à un récapitulatif encore valide envoie la demande ; /annuler, l'expiration ou toute autre réponse
 * au récapitulatif l'abandonnent sans rien créer. Le brouillon est retiré atomiquement avant l'envoi :
 * un double OUI n'envoie qu'une demande.
 */
@Component
public class CreditConversation {

    private static final Logger log = LoggerFactory.getLogger(CreditConversation.class);

    static final Duration DRAFT_TTL = Duration.ofMinutes(10);
    static final BigDecimal MIN_AMOUNT = new BigDecimal("1000");
    static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000");
    static final int MIN_MONTHS = 6;
    static final int MAX_MONTHS = 360;

    static final String NOT_LINKED = """
            Votre compte Telegram n'est pas encore lié à votre identité E-Bank.
            Connectez-vous à l'application E-Bank, ouvrez la page « Lier Telegram », générez un code \
            puis envoyez-le ici : /lier CODE""";
    static final String HELP = """
            Bienvenue sur l'assistant E-Bank.
            /lier CODE : lier ce chat à votre identité E-Bank (code généré sur la page « Lier Telegram »)
            /credit : demander un crédit (montant, durée, puis confirmation)
            /mesdemandes : voir l'état de vos demandes
            /releves : voir vos relevés bancaires mensuels
            /annuler : abandonner la demande en cours
            Vous pouvez aussi écrire librement, par exemple « je veux un crédit de 50000 MAD sur 24 mois ».""";
    static final String ASK_AMOUNT = "Quel montant souhaitez-vous emprunter ? (entre 1 000 et 1 000 000 MAD)";
    static final String ASK_DURATION = "Sur combien de mois ? (entre 6 et 360 mois)";
    static final String CANCELLED = "Demande annulée. Aucune demande de crédit n'a été envoyée.";
    static final String ABANDONED = "Demande non confirmée : elle a été abandonnée et rien n'a été envoyé. "
            + "Tapez /credit pour recommencer.";
    static final String NOTHING_TO_CONFIRM = "Aucune demande en attente de confirmation. Tapez /credit pour en commencer une.";

    private enum Step { AMOUNT, DURATION, CONFIRM }

    private record Draft(Step step, BigDecimal amount, Integer months, Instant updatedAt) {
        Draft next(Step step, BigDecimal amount, Integer months, Instant now) {
            return new Draft(step, amount, months, now);
        }
    }

    private final CreditGateway gateway;
    private final Clock clock;
    private final Map<String, Draft> drafts = new ConcurrentHashMap<>();

    @Autowired
    public CreditConversation(CreditGateway gateway) {
        this(gateway, Clock.systemUTC());
    }

    CreditConversation(CreditGateway gateway, Clock clock) {
        this.gateway = gateway;
        this.clock = clock;
    }

    /**
     * Traite un message Telegram s'il concerne le crédit (commande ou étape d'un parcours en cours).
     * Renvoie vide sinon : le message part alors vers l'assistant IA.
     */
    public Optional<String> handle(String chatId, String text) {
        String message = text == null ? "" : text.trim();
        String lower = message.toLowerCase(Locale.ROOT);
        purgeExpired();

        if (lower.equals("/start") || lower.equals("/aide")) return Optional.of(HELP);
        if (lower.startsWith("/lier")) return Optional.of(link(chatId, message.substring(5).trim()));
        if (lower.equals("/credit") || lower.equals("/crédit")) return Optional.of(start(chatId));
        if (lower.equals("/mesdemandes")) return Optional.of(myRequests(chatId));
        if (lower.equals("/releves") || lower.equals("/relevés")) return Optional.of(myStatements(chatId));
        if (lower.equals("/annuler")) return Optional.of(cancel(chatId));

        Draft draft = drafts.get(chatId);
        if (draft == null) {
            return isConfirmation(lower) ? Optional.of(NOTHING_TO_CONFIRM) : Optional.empty();
        }
        if (lower.equals("annuler") || lower.equals("non")) return Optional.of(cancel(chatId));

        return Optional.of(switch (draft.step()) {
            case AMOUNT -> onAmount(chatId, draft, message);
            case DURATION -> onDuration(chatId, draft, message);
            case CONFIRM -> isConfirmation(lower) ? confirm(chatId, draft) : abandon(chatId, draft);
        });
    }

    /** /credit : vérifie le lien puis demande le montant. */
    public String start(String chatId) {
        return withIncidentHandling(() -> {
            if (gateway.linkedIdentity(chatId).isEmpty()) return NOT_LINKED;
            drafts.put(chatId, new Draft(Step.AMOUNT, null, null, clock.instant()));
            return ASK_AMOUNT;
        });
    }

    /** Brouillon complet préparé depuis le langage naturel (outil local du LLM) : affiche le récapitulatif. */
    public String prepare(String chatId, BigDecimal amount, int months) {
        String invalid = validateAmount(amount);
        if (invalid == null) invalid = validateMonths(months);
        if (invalid != null) return invalid;
        return withIncidentHandling(() -> {
            if (gateway.linkedIdentity(chatId).isEmpty()) return NOT_LINKED;
            drafts.put(chatId, new Draft(Step.CONFIRM, amount, months, clock.instant()));
            return recap(amount, months);
        });
    }

    public String cancel(String chatId) {
        return drafts.remove(chatId) != null ? CANCELLED : "Aucune demande en cours.";
    }

    /** /mesdemandes : uniquement les demandes de l'identité liée à ce chat (résolue par le credit-service). */
    public String myRequests(String chatId) {
        return withIncidentHandling(() -> {
            if (gateway.linkedIdentity(chatId).isEmpty()) return NOT_LINKED;
            List<CreditRequestView> requests = gateway.listMyCreditRequests(chatId);
            if (requests.isEmpty()) return "Vous n'avez aucune demande de crédit. Tapez /credit pour en faire une.";
            return "Vos demandes de crédit :\n" + requests.stream().map(CreditConversation::describe)
                    .collect(Collectors.joining("\n"));
        });
    }

    /** /releves : relevés mensuels du client lié (outil MCP listMyStatements, identité résolue côté serveur). */
    public String myStatements(String chatId) {
        return withIncidentHandling(() -> {
            if (gateway.linkedIdentity(chatId).isEmpty()) return NOT_LINKED;
            List<StatementView> statements = gateway.listMyStatements(chatId);
            if (statements.isEmpty()) return "Vous n'avez encore aucun relevé. Ils sont générés au début de chaque mois.";
            return "Vos relevés mensuels :\n" + statements.stream().map(CreditConversation::describe)
                    .collect(Collectors.joining("\n"))
                    + "\nDétail et PDF : page « Mes relevés » de l'application E-Bank.";
        });
    }

    static String describe(StatementView s) {
        String account = s.accountId() == null ? "" : s.accountId().substring(0, Math.min(8, s.accountId().length()));
        return "• " + s.period() + " — compte " + account + "… — ouverture " + formatAmount(BigDecimal.valueOf(s.openingBalance()))
                + " MAD, débits " + formatAmount(BigDecimal.valueOf(s.totalDebits()))
                + ", crédits " + formatAmount(BigDecimal.valueOf(s.totalCredits()))
                + ", clôture " + formatAmount(BigDecimal.valueOf(s.closingBalance())) + " MAD";
    }

    private String link(String chatId, String code) {
        if (code.isBlank()) return "Envoyez le code affiché sur la page « Lier Telegram » : /lier CODE";
        return withIncidentHandling(() -> "Votre compte Telegram est maintenant lié à votre identité E-Bank ("
                + gateway.linkTelegramAccount(code, chatId) + "). Tapez /credit pour demander un crédit.");
    }

    private String onAmount(String chatId, Draft draft, String message) {
        BigDecimal amount = parseAmount(message);
        if (amount == null) return "Je n'ai pas compris le montant. " + ASK_AMOUNT + " (ou /annuler)";
        String invalid = validateAmount(amount);
        if (invalid != null) return invalid + " (ou /annuler)";
        drafts.replace(chatId, draft, draft.next(Step.DURATION, amount, null, clock.instant()));
        return ASK_DURATION;
    }

    private String onDuration(String chatId, Draft draft, String message) {
        Integer months = parseMonths(message);
        if (months == null) return "Je n'ai pas compris la durée. " + ASK_DURATION + " (ou /annuler)";
        String invalid = validateMonths(months);
        if (invalid != null) return invalid + " (ou /annuler)";
        drafts.replace(chatId, draft, draft.next(Step.CONFIRM, draft.amount(), months, clock.instant()));
        return recap(draft.amount(), months);
    }

    private String confirm(String chatId, Draft draft) {
        // retrait atomique : un seul OUI peut gagner, même en cas de messages simultanés
        if (!drafts.remove(chatId, draft)) return NOTHING_TO_CONFIRM;
        return withIncidentHandling(() -> {
            CreditRequestView created = gateway.submitCreditRequest(chatId, draft.amount(), draft.months());
            return "Votre demande de crédit est enregistrée. Référence : " + created.reference()
                    + "\nStatut : " + statusLabel(created.status())
                    + ". Suivez-la avec /mesdemandes.";
        });
    }

    private String abandon(String chatId, Draft draft) {
        drafts.remove(chatId, draft);
        return ABANDONED;
    }

    /**
     * Exécute un appel au credit-service. En cas d'indisponibilité : id de corrélation dans les logs (MDC)
     * et message clair pour le client. Un refus métier renvoie le message du service.
     */
    private String withIncidentHandling(Supplier<String> action) {
        String correlationId = UUID.randomUUID().toString().substring(0, 8);
        MDC.put(McpCreditGateway.CORRELATION_ID, correlationId);
        try {
            return action.get();
        } catch (CreditRejectedException e) {
            return e.getMessage();
        } catch (CreditServiceUnavailableException e) {
            log.error("credit-service indisponible [correlationId={}]", correlationId, e);
            return "Le service de crédit est momentanément indisponible. Votre demande n'a pas été enregistrée. "
                    + "Réessayez dans quelques minutes (réf. incident : " + correlationId + ").";
        } finally {
            MDC.remove(McpCreditGateway.CORRELATION_ID);
        }
    }

    private void purgeExpired() {
        Instant limit = clock.instant().minus(DRAFT_TTL);
        drafts.values().removeIf(d -> d.updatedAt().isBefore(limit));
    }

    static String recap(BigDecimal amount, int months) {
        return "Récapitulatif de votre demande de crédit :\nMontant " + formatAmount(amount) + " MAD sur "
                + months + " mois.\nRépondez OUI pour confirmer ou ANNULER.";
    }

    static String describe(CreditRequestView r) {
        StringBuilder line = new StringBuilder("• ").append(r.reference()).append(" — ")
                .append(formatAmount(r.amount())).append(" MAD sur ").append(r.durationMonths()).append(" mois — ")
                .append(statusLabel(r.status()));
        if (r.decisionReason() != null && !r.decisionReason().isBlank()) {
            line.append(" (motif : ").append(r.decisionReason()).append(")");
        }
        return line.toString();
    }

    static String statusLabel(String status) {
        if (status == null) return "Inconnu";
        return switch (status) {
            case "EN_ATTENTE" -> "En attente";
            case "ACCEPTEE" -> "Acceptée";
            case "REFUSEE" -> "Refusée";
            default -> status;
        };
    }

    private static boolean isConfirmation(String lower) {
        String word = lower.replaceAll("[\\s.!]+$", "");
        return word.equals("oui") || word.equals("confirmer") || word.equals("je confirme");
    }

    private static String validateAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(MIN_AMOUNT) < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            return "Le montant doit être compris entre 1 000 et 1 000 000 MAD.";
        }
        return null;
    }

    private static String validateMonths(int months) {
        if (months < MIN_MONTHS || months > MAX_MONTHS) return "La durée doit être comprise entre 6 et 360 mois.";
        return null;
    }

    /** "50 000", "50000 MAD", "50 000,50 dh" → 50000 / 50000.50 ; null si illisible. */
    static BigDecimal parseAmount(String text) {
        String cleaned = text.toLowerCase(Locale.ROOT).replaceAll("(mad|dhs?|dirhams?)", "")
                .replaceAll("[\\s\\u00a0\\u202f]", "").replace(',', '.');
        try {
            return new BigDecimal(cleaned);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** "24" ou "24 mois" → 24 ; null si illisible. */
    static Integer parseMonths(String text) {
        String cleaned = text.toLowerCase(Locale.ROOT).replace("mois", "").trim();
        try {
            return Integer.valueOf(cleaned);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String formatAmount(BigDecimal amount) {
        if (amount == null) return "?";
        NumberFormat format = NumberFormat.getNumberInstance(Locale.FRANCE);
        format.setMaximumFractionDigits(2);
        return format.format(amount).replace('\u202f', ' ').replace('\u00a0', ' ');
    }
}
