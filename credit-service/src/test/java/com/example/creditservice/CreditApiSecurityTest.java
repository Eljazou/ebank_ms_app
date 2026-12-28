package com.example.creditservice;

import com.example.creditservice.mcp.CreditMcpTools;
import com.example.creditservice.statements.StatementClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.mockito.Mockito.when;
import com.example.creditservice.web.CreditRequestDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Scénarios de la démonstration : droits appliqués côté serveur, décision immuable,
 * dépôt Telegram rattaché à l'identité vérifiée, mêmes indicateurs pour les deux canaux.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CreditApiSecurityTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    CreditMcpTools mcpTools;

    @MockitoBean
    StatementClient statementClient;

    private final String client1Id = UUID.randomUUID().toString();
    private final String client2Id = UUID.randomUUID().toString();

    private JwtRequestPostProcessor user(String sub, String username, String role) {
        return jwt().jwt(j -> j.subject(sub)
                        .claim("preferred_username", username)
                        .claim("name", username)
                        .claim("email", username + "@ebank.local").claim("email_verified", true)
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private JwtRequestPostProcessor client1() { return user(client1Id, "client1", "CLIENT"); }
    private JwtRequestPostProcessor client2() { return user(client2Id, "client2", "CLIENT"); }
    private JwtRequestPostProcessor advisor() { return user(UUID.randomUUID().toString(), "conseiller", "CONSEILLER"); }

    private String submitAsClient1(String body) throws Exception {
        String json = mvc.perform(post("/credits").with(client1())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.statusLabel").value("En attente"))
                .andExpect(jsonPath("$.channel").value("ANGULAR"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.reference");
    }

    private ResultActions decide(String reference, String action, JwtRequestPostProcessor who, String reason) throws Exception {
        return mvc.perform(post("/credits/{ref}/{action}", reference, action).with(who)
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"" + reason + "\"}"));
    }

    @Test
    void anonymousCallsAreRejected() throws Exception {
        mvc.perform(get("/credits/mine")).andExpect(status().isUnauthorized());
    }

    @Test
    void clientSubmitsAndSeesOnlyOwnRequests() throws Exception {
        String reference = submitAsClient1("{\"amount\":50000,\"durationMonths\":24}");
        assertThat(reference).matches("CR-\\d{4}-[A-Z2-9]{6}");

        mvc.perform(get("/credits/mine").with(client1()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reference").value(reference));
        mvc.perform(get("/credits/mine").with(client2()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void anotherClientCannotReadSomeoneElsesRequest() throws Exception {
        String reference = submitAsClient1("{\"amount\":20000,\"durationMonths\":12}");
        mvc.perform(get("/credits/{ref}", reference).with(client2())).andExpect(status().isForbidden());
        mvc.perform(get("/credits/{ref}", reference).with(client1())).andExpect(status().isOk());
        mvc.perform(get("/credits/{ref}", reference).with(advisor())).andExpect(status().isOk());
    }

    @Test
    void clientCannotDecideNorReadDashboardNorListAll() throws Exception {
        String reference = submitAsClient1("{\"amount\":15000,\"durationMonths\":12}");
        decide(reference, "accept", client1(), "moi-même").andExpect(status().isForbidden());
        mvc.perform(get("/credits/stats").with(client1())).andExpect(status().isForbidden());
        mvc.perform(get("/credits").with(client1())).andExpect(status().isForbidden());
    }

    @Test
    void advisorCannotSubmitAsClient() throws Exception {
        mvc.perform(post("/credits").with(advisor()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":15000,\"durationMonths\":12}")).andExpect(status().isForbidden());
    }

    @Test
    void invalidAmountsAndDurationsAreRejected() throws Exception {
        for (String body : List.of("{\"amount\":10,\"durationMonths\":12}",
                "{\"amount\":50000,\"durationMonths\":2}",
                "{\"durationMonths\":12}",
                "{\"amount\":\"abc\",\"durationMonths\":12}")) {
            mvc.perform(post("/credits").with(client1()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void decisionRequiresReasonAndIsFinal() throws Exception {
        String reference = submitAsClient1("{\"amount\":30000,\"durationMonths\":36}");
        decide(reference, "accept", advisor(), " ").andExpect(status().isBadRequest());
        decide(reference, "accept", advisor(), "Dossier complet")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTEE"))
                .andExpect(jsonPath("$.decisionReason").value("Dossier complet"))
                .andExpect(jsonPath("$.decidedAt").exists());
        decide(reference, "refuse", advisor(), "Changement d'avis").andExpect(status().isConflict());

        mvc.perform(get("/credits/{ref}", reference).with(client1()))
                .andExpect(jsonPath("$.status").value("ACCEPTEE"));
    }

    @Test
    void unknownReferenceGives404() throws Exception {
        mvc.perform(get("/credits/CR-0000-XXXXXX").with(advisor())).andExpect(status().isNotFound());
    }

    @Test
    void telegramRequestIsAttachedToTheLinkedIdentityAndFeedsTheSameDashboard() throws Exception {
        String codeJson = mvc.perform(post("/telegram/link-code").with(client1()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String code = JsonPath.read(codeJson, "$.code");
        String chatId = "chat-" + UUID.randomUUID();

        assertThatThrownBy(() -> mcpTools.submitCreditRequest(chatId, new BigDecimal("40000"), 48))
                .hasMessageContaining("n'est lié à aucun compte");

        assertThat(mcpTools.linkTelegramAccount(code, chatId).username()).isEqualTo("client1");
        assertThatThrownBy(() -> mcpTools.linkTelegramAccount(code, "other-chat"))
                .hasMessageContaining("invalide ou expiré");

        mvc.perform(get("/telegram/link").with(client1()))
                .andExpect(jsonPath("$.linked").value(true))
                .andExpect(jsonPath("$.chatId").value(chatId));

        CreditRequestDto viaTelegram = mcpTools.submitCreditRequest(chatId, new BigDecimal("40000"), 48);
        assertThat(viaTelegram.channel().name()).isEqualTo("TELEGRAM");
        assertThat(mcpTools.listMyCreditRequests(chatId)).extracting(CreditRequestDto::reference)
                .contains(viaTelegram.reference());

        mvc.perform(get("/credits/mine").with(client1()))
                .andExpect(jsonPath("$[?(@.reference == '" + viaTelegram.reference() + "')].channel").value("TELEGRAM"));
        mvc.perform(get("/credits/{ref}", viaTelegram.reference()).with(client2())).andExpect(status().isForbidden());

        decide(viaTelegram.reference(), "refuse", advisor(), "Taux d'endettement trop élevé").andExpect(status().isOk());
        assertThat(mcpTools.listMyCreditRequests(chatId))
                .filteredOn(r -> r.reference().equals(viaTelegram.reference()))
                .extracting(CreditRequestDto::statusLabel).containsExactly("Refusée");

        mvc.perform(get("/credits/stats").with(advisor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byChannel.TELEGRAM").isNumber())
                .andExpect(jsonPath("$.refused").isNumber())
                .andExpect(jsonPath("$.averageDecisionHours").isNumber());
    }

    @Test
    void telegramStatementsUseTheEmailOfTheLinkedIdentity() throws Exception {
        String codeJson = mvc.perform(post("/telegram/link-code").with(client1()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String code = JsonPath.read(codeJson, "$.code");
        String chatId = "chat-" + UUID.randomUUID();
        mcpTools.linkTelegramAccount(code, chatId);
        var summary = new StatementClient.StatementSummary(1L, "acc-1", "CURRENT-ACCOUNT", "2026-11",
                100, 150, 10, 60, 2);
        when(statementClient.statementsOf("client1@ebank.local")).thenReturn(List.of(summary));

        assertThat(mcpTools.listMyStatements(chatId)).containsExactly(summary);
        assertThatThrownBy(() -> mcpTools.listMyStatements("unlinked-chat")).isInstanceOf(RuntimeException.class);
    }

    @Test
    void mcpEndpointIsReservedToTheBotAccount() throws Exception {
        mvc.perform(post("/mcp").with(client1()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/mcp")).andExpect(status().isUnauthorized());
    }
}
