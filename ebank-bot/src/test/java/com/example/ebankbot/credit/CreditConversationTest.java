package com.example.ebankbot.credit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CreditConversationTest {

    private static final String CHAT = "123456";

    private CreditGateway gateway;
    private MutableClock clock;
    private CreditConversation conversation;

    @BeforeEach
    void setUp() {
        gateway = mock(CreditGateway.class);
        when(gateway.linkedIdentity(CHAT)).thenReturn(Optional.of("Client Un"));
        when(gateway.submitCreditRequest(anyString(), any(), anyInt())).thenReturn(
                new CreditRequestView("CR-2026-0001", "EN_ATTENTE", new BigDecimal("50000"), 24,
                        "2026-12-21T10:00:00Z", null, null));
        clock = new MutableClock(Instant.parse("2026-12-21T10:00:00Z"));
        conversation = new CreditConversation(gateway, clock);
    }

    private String send(String text) {
        return conversation.handle(CHAT, text).orElse(null);
    }

    private void reachRecap() {
        assertThat(send("/credit")).isEqualTo(CreditConversation.ASK_AMOUNT);
        assertThat(send("50 000")).isEqualTo(CreditConversation.ASK_DURATION);
        assertThat(send("24 mois")).contains("Montant 50 000 MAD sur 24 mois").contains("OUI");
    }

    @Test
    void ouiAfterRecapSubmitsExactlyOnceWithTheChatId() {
        reachRecap();
        verify(gateway, never()).submitCreditRequest(anyString(), any(), anyInt());

        assertThat(send("OUI")).contains("CR-2026-0001").contains("En attente");

        verify(gateway, times(1)).submitCreditRequest(CHAT, new BigDecimal("50000"), 24);
    }

    @Test
    void doubleOuiSubmitsOnlyOnce() {
        reachRecap();
        send("oui");
        assertThat(send("oui")).isEqualTo(CreditConversation.NOTHING_TO_CONFIRM);

        verify(gateway, times(1)).submitCreditRequest(anyString(), any(), anyInt());
    }

    @Test
    void nothingIsSubmittedWithoutOui() {
        send("/credit");
        send("oui");          // pas un montant : redemande
        send("50000");
        send("oui");          // pas une durée : redemande
        send("24");
        verify(gateway, never()).submitCreditRequest(anyString(), any(), anyInt());
    }

    @Test
    void cancelBeforeConfirmationCreatesNothing() {
        reachRecap();
        assertThat(send("/annuler")).isEqualTo(CreditConversation.CANCELLED);
        assertThat(send("OUI")).isEqualTo(CreditConversation.NOTHING_TO_CONFIRM);

        verify(gateway, never()).submitCreditRequest(anyString(), any(), anyInt());
    }

    @Test
    void wordAnnulerAlsoCancels() {
        reachRecap();
        assertThat(send("ANNULER")).isEqualTo(CreditConversation.CANCELLED);
        verify(gateway, never()).submitCreditRequest(anyString(), any(), anyInt());
    }

    @Test
    void expiredDraftCreatesNothing() {
        reachRecap();
        clock.advance(Duration.ofMinutes(11));

        assertThat(send("OUI")).isEqualTo(CreditConversation.NOTHING_TO_CONFIRM);
        verify(gateway, never()).submitCreditRequest(anyString(), any(), anyInt());
    }

    @Test
    void unrelatedMessageAtRecapAbandonsTheDraft() {
        reachRecap();
        assertThat(send("quel est le solde de mon compte ?")).isEqualTo(CreditConversation.ABANDONED);
        assertThat(send("OUI")).isEqualTo(CreditConversation.NOTHING_TO_CONFIRM);

        verify(gateway, never()).submitCreditRequest(anyString(), any(), anyInt());
    }

    @Test
    void ordinaryMessagesWithoutDraftGoToTheAssistant() {
        assertThat(conversation.handle(CHAT, "Bonjour")).isEmpty();
    }

    @Test
    void outOfRangeValuesAreAskedAgain() {
        send("/credit");
        assertThat(send("500")).contains("entre 1 000 et 1 000 000");
        send("2000");
        assertThat(send("400")).contains("entre 6 et 360");
        verify(gateway, never()).submitCreditRequest(anyString(), any(), anyInt());
    }

    @Test
    void unlinkedChatIsRefused() {
        when(gateway.linkedIdentity("999")).thenReturn(Optional.empty());

        assertThat(conversation.handle("999", "/credit")).contains(CreditConversation.NOT_LINKED);
        assertThat(conversation.prepare("999", new BigDecimal("50000"), 24)).isEqualTo(CreditConversation.NOT_LINKED);
        assertThat(conversation.handle("999", "/mesdemandes")).contains(CreditConversation.NOT_LINKED);
        assertThat(conversation.handle("999", "OUI")).contains(CreditConversation.NOTHING_TO_CONFIRM);

        verify(gateway, never()).submitCreditRequest(anyString(), any(), anyInt());
        verify(gateway, never()).listMyCreditRequests(anyString());
    }

    @Test
    void unavailableServiceGivesFriendlyMessageWithIncidentReference() {
        reachRecap();
        when(gateway.submitCreditRequest(anyString(), any(), anyInt()))
                .thenThrow(new CreditServiceUnavailableException("down", new java.net.ConnectException()));

        String reply = send("OUI");

        assertThat(reply).startsWith("Le service de crédit est momentanément indisponible")
                .contains("n'a pas été enregistrée")
                .containsPattern("réf\\. incident : [0-9a-f]{8}\\)");
    }

    @Test
    void unavailableServiceWhenStartingDoesNotOpenADraft() {
        when(gateway.linkedIdentity(CHAT)).thenThrow(new CreditServiceUnavailableException("down", null));

        assertThat(send("/credit")).startsWith("Le service de crédit est momentanément indisponible");
        assertThat(send("50000")).isNull();
    }

    @Test
    void rejectionMessageFromServiceIsShown() {
        when(gateway.linkTelegramAccount("BAD", CHAT))
                .thenThrow(new CreditRejectedException("Code de liaison invalide ou expiré."));
        assertThat(send("/lier BAD")).isEqualTo("Code de liaison invalide ou expiré.");

        when(gateway.linkTelegramAccount("AB12CD", CHAT)).thenReturn("Client Un");
        assertThat(send("/lier AB12CD")).contains("lié").contains("Client Un");
    }

    @Test
    void naturalLanguageDraftStillNeedsOui() {
        CreditTools tools = new CreditTools(conversation);
        ToolContext context = new ToolContext(Map.of(CreditTools.CHAT_ID, CHAT));

        assertThat(tools.prepareCreditRequest(new BigDecimal("50000"), 24, context)).contains("Répondez OUI");
        verify(gateway, never()).submitCreditRequest(anyString(), any(), anyInt());

        send("OUI");
        verify(gateway, times(1)).submitCreditRequest(CHAT, new BigDecimal("50000"), 24);
    }

    @Test
    void toolWithoutChatIdDoesNothing() {
        CreditTools tools = new CreditTools(conversation);
        tools.prepareCreditRequest(new BigDecimal("50000"), 24, new ToolContext(Map.of()));
        assertThat(send("OUI")).isEqualTo(CreditConversation.NOTHING_TO_CONFIRM);
        verify(gateway, never()).linkedIdentity(anyString());
    }

    @Test
    void myRequestsShowsFrenchStatusesAndReason() {
        when(gateway.listMyCreditRequests(CHAT)).thenReturn(List.of(
                new CreditRequestView("CR-1", "EN_ATTENTE", new BigDecimal("50000"), 24, null, null, null),
                new CreditRequestView("CR-2", "ACCEPTEE", new BigDecimal("10000"), 12, null, "Dossier complet", null),
                new CreditRequestView("CR-3", "REFUSEE", new BigDecimal("900000"), 360, null, "Taux d'endettement", null)));

        String reply = send("/mesdemandes");

        assertThat(reply).contains("CR-1").contains("En attente")
                .contains("CR-2").contains("Acceptée")
                .contains("CR-3").contains("Refusée").contains("Taux d'endettement");
        verify(gateway).listMyCreditRequests(CHAT);
    }

    /** Horloge réglable pour tester l'expiration sans attendre. */
    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    void statementsAreListedForTheLinkedChatOnly() {
        when(gateway.linkedIdentity(CHAT)).thenReturn(java.util.Optional.of("Sara Alaoui"));
        when(gateway.listMyStatements(CHAT)).thenReturn(List.of(
                new StatementView(1L, "045ac043-c17f", "SAVING-ACCOUNT", "2026-11", 34205.55, 31785.60, 7376.68, 4956.73, 7)));

        String reply = conversation.handle(CHAT, "/releves").orElseThrow();

        org.assertj.core.api.Assertions.assertThat(reply).contains("2026-11").contains("045ac043");
        verify(gateway).listMyStatements(CHAT);
    }

    @Test
    void statementsRequireALinkedChat() {
        when(gateway.linkedIdentity(CHAT)).thenReturn(java.util.Optional.empty());

        org.assertj.core.api.Assertions.assertThat(conversation.handle(CHAT, "/releves").orElseThrow())
                .isEqualTo(CreditConversation.NOT_LINKED);
        verify(gateway, never()).listMyStatements(anyString());
    }
}
