package com.example.ebankbot.credit;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.annotation.PreDestroy;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Client MCP dédié au credit-service, construit à la main (hors des connexions auto-configurées
 * spring.ai.mcp.client.*) : ses outils ne sont donc jamais proposés au LLM.
 * Chaque requête HTTP porte un jeton client-credentials Keycloak (client ebank-bot, rôle BOT),
 * mis en cache jusqu'à 30 s avant son expiration, et l'en-tête X-Correlation-Id.
 */
@Component
public class McpCreditGateway implements CreditGateway {

    static final String CORRELATION_ID = "correlationId";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final String baseUrl;
    private final String tokenUrl;
    private final String clientId;
    private final String clientSecret;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final JsonMapper json = JsonMapper.builder().build();

    private McpSyncClient client;
    // verrou séparé : le jeton est demandé depuis les threads du transport pendant initialize()
    private final Object tokenLock = new Object();
    private String accessToken;
    private Instant tokenExpiresAt = Instant.EPOCH;

    public McpCreditGateway(
            @Value("${ebank.credit.base-url:http://localhost:8059}") String baseUrl,
            @Value("${ebank.credit.token-url:http://localhost:8080/realms/ebank/protocol/openid-connect/token}") String tokenUrl,
            @Value("${ebank.credit.client-id:ebank-bot}") String clientId,
            // valeur par défaut = secret du realm de démonstration (docs/suite-contracts.md)
            @Value("${ebank.credit.client-secret:ebank-bot-secret}") String clientSecret) {
        this.baseUrl = baseUrl;
        this.tokenUrl = tokenUrl;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    @Override
    public String linkTelegramAccount(String linkCode, String telegramChatId) {
        return displayName(call("linkTelegramAccount", Map.of("linkCode", linkCode, "telegramChatId", telegramChatId)));
    }

    @Override
    public Optional<String> linkedIdentity(String telegramChatId) {
        try {
            return Optional.of(displayName(call("getLinkedIdentity", Map.of("telegramChatId", telegramChatId))));
        } catch (CreditRejectedException notLinked) {
            return Optional.empty();
        }
    }

    @Override
    public CreditRequestView submitCreditRequest(String telegramChatId, BigDecimal amount, int durationMonths) {
        String text = call("submitCreditRequest",
                Map.of("telegramChatId", telegramChatId, "amount", amount, "durationMonths", durationMonths));
        return json.readValue(text, CreditRequestView.class);
    }

    @Override
    public List<CreditRequestView> listMyCreditRequests(String telegramChatId) {
        String text = call("listMyCreditRequests", Map.of("telegramChatId", telegramChatId));
        return json.readValue(text, new TypeReference<List<CreditRequestView>>() { });
    }

    @Override
    public List<StatementView> listMyStatements(String telegramChatId) {
        String text = call("listMyStatements", Map.of("telegramChatId", telegramChatId));
        return json.readValue(text, new TypeReference<List<StatementView>>() { });
    }

    /** Appelle un outil et renvoie son texte ; distingue refus métier et indisponibilité. */
    private String call(String tool, Map<String, Object> arguments) {
        McpSchema.CallToolResult result;
        try {
            result = client().callTool(new McpSchema.CallToolRequest(tool, arguments));
        } catch (McpError e) {
            if (e.getJsonRpcError() != null) throw new CreditRejectedException(e.getMessage());
            throw unavailable(tool, e);
        } catch (RuntimeException e) {
            throw unavailable(tool, e);
        }
        String text = result.content().stream()
                .filter(McpSchema.TextContent.class::isInstance)
                .map(c -> ((McpSchema.TextContent) c).text())
                .collect(Collectors.joining("\n"));
        if (Boolean.TRUE.equals(result.isError())) throw new CreditRejectedException(text);
        return text;
    }

    private CreditServiceUnavailableException unavailable(String tool, RuntimeException cause) {
        reset();
        return new CreditServiceUnavailableException("Appel MCP " + tool + " impossible", cause);
    }

    private synchronized McpSyncClient client() {
        if (client == null) {
            HttpClientStreamableHttpTransport transport = HttpClientStreamableHttpTransport.builder(baseUrl)
                    .endpoint("/mcp")
                    .connectTimeout(Duration.ofSeconds(5))
                    .httpRequestCustomizer((request, method, uri, body, context) -> {
                        request.header("Authorization", "Bearer " + token());
                        Object correlationId = context.get(CORRELATION_ID);
                        if (correlationId != null) request.header("X-Correlation-Id", correlationId.toString());
                    })
                    .build();
            McpSyncClient created = McpClient.sync(transport)
                    .clientInfo(new McpSchema.Implementation("ebank-bot-credit", "1.0"))
                    .requestTimeout(TIMEOUT)
                    .initializationTimeout(TIMEOUT)
                    // capture l'id de corrélation du thread appelant (MDC) pour l'en-tête HTTP
                    .transportContextProvider(() -> MDC.get(CORRELATION_ID) == null ? McpTransportContext.EMPTY
                            : McpTransportContext.create(Map.of(CORRELATION_ID, MDC.get(CORRELATION_ID))))
                    .build();
            try {
                created.initialize();
            } catch (RuntimeException e) {
                created.close();
                throw e;
            }
            client = created;
        }
        return client;
    }

    /** Jeton client-credentials, renouvelé 30 s avant son expiration. */
    private String token() {
        synchronized (tokenLock) {
            return fetchTokenIfNeeded();
        }
    }

    private String fetchTokenIfNeeded() {
        if (accessToken != null && Instant.now().isBefore(tokenExpiresAt)) return accessToken;
        String form = "grant_type=client_credentials"
                + "&client_id=" + URLEncoder.encode(clientId, StandardCharsets.UTF_8)
                + "&client_secret=" + URLEncoder.encode(clientSecret, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create(tokenUrl))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Keycloak a refusé le jeton du bot (HTTP " + response.statusCode() + ")");
            }
            JsonNode body = json.readTree(response.body());
            accessToken = body.get("access_token").asString();
            tokenExpiresAt = Instant.now().plusSeconds(Math.max(0, body.path("expires_in").asLong(60) - 30));
            return accessToken;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Obtention du jeton interrompue", e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Keycloak injoignable", e);
        }
    }

    /** Après une panne, on repart d'une session MCP et d'un jeton neufs. */
    private synchronized void reset() {
        synchronized (tokenLock) {
            accessToken = null;
        }
        if (client != null) {
            try {
                client.close();
            } catch (RuntimeException ignored) {
                // la connexion est déjà perdue
            }
            client = null;
        }
    }

    /** Le service renvoie un objet JSON (username, fullName...) ou un simple texte. */
    private String displayName(String text) {
        try {
            JsonNode node = json.readTree(text);
            if (node.isObject()) {
                for (String field : List.of("fullName", "name", "username")) {
                    JsonNode value = node.path(field);
                    if (value.isString() && !value.asString().isBlank()) return value.asString();
                }
            }
            if (node.isString()) return node.asString();
        } catch (RuntimeException notJson) {
            // texte brut
        }
        return text.trim();
    }

    @PreDestroy
    void close() {
        reset();
    }
}
