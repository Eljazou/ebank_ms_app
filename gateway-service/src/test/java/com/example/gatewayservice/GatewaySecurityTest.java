package com.example.gatewayservice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

/** Les routes inconnues répondent 404 une fois la sécurité passée : c'est ce qui prouve l'accès. */
@SpringBootTest(properties = {"eureka.client.enabled=false"})
class GatewaySecurityTest {

    @Autowired
    ApplicationContext context;

    WebTestClient client;

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToApplicationContext(context).apply(springSecurity()).configureClient().build();
    }

    private WebTestClient as(String role) {
        return client.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    @Test
    void anonymousCallsAreRejected() {
        client.get().uri("/CREDIT-SERVICE/credits/mine").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void clientCannotReachAdvisorOnlyServices() {
        as("CLIENT").get().uri("/ANALYTICS-SERVICE/analytics/summary").exchange().expectStatus().isForbidden();
        as("CLIENT").get().uri("/CUSTOMER-SERVICE/customers").exchange().expectStatus().isForbidden();
    }

    @Test
    void advisorPassesTheGateway() {
        as("CONSEILLER").get().uri("/ANALYTICS-SERVICE/analytics/summary").exchange().expectStatus().isNotFound();
    }

    @Test
    void mcpServerIsNotExposedThroughTheGateway() {
        as("BOT").post().uri("/CREDIT-SERVICE/mcp").exchange().expectStatus().isForbidden();
    }
}
