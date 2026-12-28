package com.example.statementservice;

import com.example.statementservice.batch.EbankOperationsClient;
import com.example.statementservice.batch.MonthlyAccountOperations;
import com.example.statementservice.batch.MonthlyAccountOperations.Operation;
import com.example.statementservice.batch.StatementJobRunner;
import com.example.statementservice.batch.StatementJobRunner.JobRunResult;
import com.example.statementservice.domain.Statement;
import com.example.statementservice.domain.StatementRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Démonstration attendue : le job génère un relevé par compte actif sur le mois, avec les bons montants,
 * et une relance pour le même mois ne crée aucun doublon. Droits : un client ne voit que ses relevés.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MonthlyStatementJobTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    StatementJobRunner runner;
    @Autowired
    StatementRepository repository;
    @MockitoBean
    EbankOperationsClient ebank;

    static final YearMonth MONTH = YearMonth.of(2026, 11);

    @BeforeEach
    void data() {
        repository.deleteAll();
        when(ebank.monthlyOperations(anyString())).thenReturn(List.of(
                new MonthlyAccountOperations("acc-1", "CURRENT-ACCOUNT", 1, "Sara Alaoui", "client1@ebank.local",
                        MONTH.toString(), 1500.00, List.of(
                        op("o1", "acc-1", "CREDIT", 2000.00, "2026-11-03T09:00:00Z", "Virement salaire"),
                        op("o2", "acc-1", "DEBIT", 450.50, "2026-11-10T12:00:00Z", "Loyer"),
                        op("o3", "acc-1", "DEBIT", 49.50, "2026-11-20T18:00:00Z", "Abonnement téléphone"))),
                new MonthlyAccountOperations("acc-2", "SAVING-ACCOUNT", 2, "Youssef Bennani", "client2@ebank.local",
                        MONTH.toString(), 10000.00, List.of(
                        op("o4", "acc-2", "CREDIT", 300.00, "2026-11-15T10:00:00Z", "Dépôt espèces"))),
                // compte sans opération sur le mois : pas de relevé
                new MonthlyAccountOperations("acc-3", "SAVING-ACCOUNT", 3, "Imane", "imane@gmail.com",
                        MONTH.toString(), 500.00, List.of())));
    }

    static Operation op(String id, String acc, String type, double amount, String at, String label) {
        return new Operation(id, acc, type, amount, Instant.parse(at), label);
    }

    @Test
    void generatesOneStatementPerActiveAccountWithCorrectTotals() {
        JobRunResult result = runner.run(MONTH);

        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(result.created()).isEqualTo(2);
        Statement s = repository.findByAccountIdAndPeriod("acc-1", "2026-11").orElseThrow();
        assertThat(s.getTotalCredits()).isEqualTo(2000.00);
        assertThat(s.getTotalDebits()).isEqualTo(500.00);
        assertThat(s.getClosingBalance()).isEqualTo(1500.00);
        assertThat(s.getOpeningBalance()).isEqualTo(0.00);
        assertThat(s.getOperationCount()).isEqualTo(3);
        assertThat(s.getLines()).hasSize(3);
        assertThat(repository.findByAccountIdAndPeriod("acc-3", "2026-11")).isEmpty();
    }

    @Test
    void rerunForSameMonthCreatesNoDuplicate() {
        runner.run(MONTH);
        JobRunResult second = runner.run(MONTH);

        assertThat(second.status()).isEqualTo("COMPLETED");
        assertThat(second.created()).isZero();
        assertThat(second.updated()).isEqualTo(2);
        assertThat(repository.countByPeriod("2026-11")).isEqualTo(2);
        assertThat(repository.findByAccountIdAndPeriod("acc-1", "2026-11").orElseThrow().getLines()).hasSize(3);
    }

    private JwtRequestPostProcessor user(String username, String email, String role) {
        return jwt().jwt(j -> j.subject(username).claim("preferred_username", username)
                        .claim("email", email == null ? "" : email).claim("email_verified", email != null)
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private JwtRequestPostProcessor client1() { return user("client1", "client1@ebank.local", "CLIENT"); }
    private JwtRequestPostProcessor client2() { return user("client2", "client2@ebank.local", "CLIENT"); }
    private JwtRequestPostProcessor advisor() { return user("conseiller", "conseiller@ebank.local", "CONSEILLER"); }

    @Test
    void rightsAreEnforcedServerSide() throws Exception {
        mvc.perform(post("/statements/jobs").param("month", "2026-11").with(client1())).andExpect(status().isForbidden());
        mvc.perform(post("/statements/jobs").param("month", "2026-11").with(advisor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(2));

        String body = mvc.perform(get("/statements/mine").with(client1()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].accountId").value("acc-1"))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$[0].id");

        mvc.perform(get("/statements/" + id).with(client1())).andExpect(status().isOk())
                .andExpect(jsonPath("$.lines.length()").value(3));
        mvc.perform(get("/statements/" + id).with(client2())).andExpect(status().isForbidden());
        mvc.perform(get("/statements/" + id + "/pdf").with(client2())).andExpect(status().isForbidden());
        mvc.perform(get("/statements").with(client1())).andExpect(status().isForbidden());
        mvc.perform(get("/statements").param("month", "2026-11").with(advisor()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));

        byte[] pdf = mvc.perform(get("/statements/" + id + "/pdf").with(client1()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
    }

    @Test
    void botReadsStatementsOfTheLinkedCustomerOnly() throws Exception {
        runner.run(MONTH);
        JwtRequestPostProcessor bot = user("service-account-ebank-bot", null, "BOT");
        mvc.perform(get("/statements/customer").param("email", "client1@ebank.local").with(bot))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].accountId").value("acc-1"));
        mvc.perform(get("/statements/customer").param("email", "client1@ebank.local").with(client2()))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidMonthIsRejected() throws Exception {
        mvc.perform(post("/statements/jobs").param("month", "novembre").with(advisor())).andExpect(status().isBadRequest());
        mvc.perform(post("/statements/jobs").param("month", "2999-01").with(advisor())).andExpect(status().isBadRequest());
    }
}
