package com.example.creditservice.statements;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

/**
 * Consultation REST du statement-service pour l'outil MCP listMyStatements. L'appel porte le jeton du bot
 * (rôle BOT) reçu sur /mcp ; l'e-mail transmis vient du lien Telegram enregistré ici, jamais du bot.
 */
@Component
public class StatementClient {

    private final LoadBalancerClient loadBalancer;
    private final String serviceId;
    private final RestClient restClient = RestClient.create();

    public StatementClient(LoadBalancerClient loadBalancer,
                           @Value("${ebank.statements.service-id:statement-service}") String serviceId) {
        this.loadBalancer = loadBalancer;
        this.serviceId = serviceId;
    }

    public List<StatementSummary> statementsOf(String email) {
        ServiceInstance instance = loadBalancer.choose(serviceId);
        if (instance == null) throw new StatementsUnavailableException("Aucune instance de " + serviceId, null);
        try {
            List<StatementSummary> body = restClient.get()
                    .uri(instance.getUri() + "/statements/customer?email={email}", email)
                    .header("Authorization", "Bearer " + currentToken())
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            return body != null ? body : List.of();
        } catch (RestClientException e) {
            throw new StatementsUnavailableException("statement-service injoignable", e);
        }
    }

    private static String currentToken() {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt) {
            return jwt.getToken().getTokenValue();
        }
        throw new IllegalStateException("Aucun jeton à relayer vers le statement-service");
    }

    public record StatementSummary(Long id, String accountId, String accountType, String period,
                                   double openingBalance, double closingBalance, double totalDebits,
                                   double totalCredits, int operationCount) {
    }

    public static class StatementsUnavailableException extends RuntimeException {
        public StatementsUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
