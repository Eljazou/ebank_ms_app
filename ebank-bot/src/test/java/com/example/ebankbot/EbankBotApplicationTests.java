package com.example.ebankbot;

import com.example.ebankbot.agents.EbankAiAgent;
import com.example.ebankbot.credit.CreditConversation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.ai.tool.ToolCallbackProvider;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Chargement du contexte sans réseau : pas de serveurs MCP, pas d'Eureka, pas de Discord ni de Telegram
 * (les jetons éventuels de secrets.properties sont écrasés), clé LLM factice.
 * Le client MCP du credit-service est paresseux : il ne se connecte qu'au premier appel.
 */
@SpringBootTest(properties = {
        "spring.ai.mcp.client.enabled=false",
        "spring.cloud.discovery.enabled=false",
        "eureka.client.enabled=false",
        "spring.ai.openai.api-key=test-key",
        "telegram.bot.token=",
        "spring.autoconfigure.exclude=com.zgamelogic.discord.components.DiscordBot,"
                + "com.zgamelogic.discord.components.DiscordListener,"
                + "com.zgamelogic.discord.components.DiscordDispatcher,"
                + "com.zgamelogic.discord.services.IronWood"
})
class EbankBotApplicationTests {

    @TestConfiguration
    static class NoMcpServers {
        @Bean
        ToolCallbackProvider noRemoteTools() {
            return ToolCallbackProvider.from(List.of());
        }
    }

    @Autowired
    EbankAiAgent agent;

    @Autowired
    CreditConversation creditConversation;

    @Test
    void contextLoads() {
        assertThat(agent).isNotNull();
        assertThat(creditConversation).isNotNull();
    }
}
