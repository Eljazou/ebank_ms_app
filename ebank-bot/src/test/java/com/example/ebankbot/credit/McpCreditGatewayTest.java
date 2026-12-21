package com.example.ebankbot.credit;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Sans credit-service ni Keycloak (port local fermé) : l'échec est remonté comme une indisponibilité. */
class McpCreditGatewayTest {

    private final McpCreditGateway gateway = new McpCreditGateway(
            "http://127.0.0.1:1", "http://127.0.0.1:1/token", "ebank-bot", "unused");

    @Test
    void unreachableServiceIsReportedAsUnavailable() {
        assertThatThrownBy(() -> gateway.submitCreditRequest("123", new BigDecimal("50000"), 24))
                .isInstanceOf(CreditServiceUnavailableException.class);
        // un second appel repart d'une connexion neuve et échoue de la même façon
        assertThatThrownBy(() -> gateway.linkedIdentity("123"))
                .isInstanceOf(CreditServiceUnavailableException.class);
    }
}
