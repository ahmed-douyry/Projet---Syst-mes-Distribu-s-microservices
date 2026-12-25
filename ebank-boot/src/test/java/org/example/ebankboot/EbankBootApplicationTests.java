package org.example.ebankboot;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.example.ebankboot.telegram.TelegramBot;
import org.example.ebankboot.agents.EbankAIAgent;

@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "spring.ai.openai.api-key=test",
        "discord.token=test",
        "telegram.token=test",
        "spring.cloud.discovery.enabled=false",
        "spring.ai.mcp.client.enabled=false",
        "ebank.credit.annual-rate=4.5",
        "ebank.credit.currency=MAD",
        "spring.datasource.url=jdbc:h2:mem:contexttest;DB_CLOSE_DELAY=-1"
})
class EbankBootApplicationTests {
    @MockitoBean TelegramBot telegramBot;
    @MockitoBean EbankAIAgent agent;
    @MockitoBean com.zgamelogic.discord.components.DiscordBot discordBot;
    @Autowired MockMvc mvc;

    @Test
    void contextLoads() {
    }

    @Test
    void creditAndNotificationRoutesRequireClientRole() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/credit/config"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isUnauthorized());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/credit/config")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt()
                                .jwt(jwt -> jwt.subject("advisor").claim("realm_access", java.util.Map.of("roles", java.util.List.of("CONSEILLER"))))))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/credit/config")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt()
                                .jwt(jwt -> jwt.subject("client").claim("realm_access", java.util.Map.of("roles", java.util.List.of("CLIENT"))))))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
    }

    @Test
    void creditDecisionProducesNotificationForOwner() throws Exception {
        var client = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt()
                .jwt(jwt -> jwt.subject("integration-client").claim("realm_access", java.util.Map.of("roles", java.util.List.of("CLIENT"))));
        var advisor = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt()
                .jwt(jwt -> jwt.subject("integration-advisor").claim("realm_access", java.util.Map.of("roles", java.util.List.of("CONSEILLER"))));
        String creation = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/credit-applications")
                        .with(client).contentType("application/json").content("{\"amount\":10000,\"durationMonths\":24}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        String reference = java.util.regex.Pattern.compile("\\\"reference\\\":\\\"([^\\\"]+)\\\"").matcher(creation).results()
                .map(match -> match.group(1)).findFirst().orElseThrow();

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/credit-applications/{reference}/decision", reference)
                        .with(advisor).contentType("application/json").content("{\"decision\":\"ACCEPTED\",\"reason\":\"Dossier complet\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.status").value("ACCEPTED"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/notifications/unread-count").with(client))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.unread").value(1));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/notifications/mine").with(client))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$[0].reference").value(reference));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/notifications/mine")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt()
                                .jwt(jwt -> jwt.subject("other-client").claim("realm_access", java.util.Map.of("roles", java.util.List.of("CLIENT"))))))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.length()").value(0));
    }

}
