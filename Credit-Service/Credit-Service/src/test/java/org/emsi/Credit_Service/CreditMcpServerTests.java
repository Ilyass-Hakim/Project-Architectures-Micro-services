package org.emsi.Credit_Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.emsi.Credit_Service.clients.CustomerRestClient;
import org.emsi.Credit_Service.enums.Channel;
import org.emsi.Credit_Service.model.Customer;
import org.emsi.Credit_Service.repository.CreditRequestRepository;
import org.emsi.Credit_Service.service.TelegramLinkService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "DISCOVERY_ENABLED=false",
        "credit.seed-data=false",
        "spring.datasource.url=jdbc:h2:mem:credit-mcp-test" })
class CreditMcpServerTests {

    @TestConfiguration
    static class TestTokens {
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> {
                List<String> roles = switch (token) {
                    case "agent-token" -> List.of("AGENT");
                    case "client-token" -> List.of("CLIENT");
                    default -> throw new BadJwtException("Invalid token");
                };
                return Jwt.withTokenValue(token).header("alg", "none")
                        .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300))
                        .claim("preferred_username", token)
                        .claim("realm_access", Map.of("roles", roles))
                        .build();
            };
        }
    }

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private TelegramLinkService linkService;

    @Autowired
    private CreditRequestRepository repository;

    @MockitoBean
    private CustomerRestClient customerRestClient;

    @MockitoBean
    private KafkaTemplate<String, String> kafkaTemplate;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        when(customerRestClient.findCustomerById(anyLong()))
                .thenAnswer(call -> new Customer(call.getArgument(0), "Customer", "customer@gmail.com"));
    }

    @Test
    void agentLinksTelegramChatThenSubmitsAndFollowsRequests() {
        String code = linkService.createCode(2L).code();
        try (McpSyncClient client = client("agent-token")) {
            assertThat(client.initialize().serverInfo().name()).isEqualTo("credit-mcp-server");
            assertThat(client.listTools().tools().stream().map(McpSchema.Tool::name).toList())
                    .contains("linkTelegramAccount", "isTelegramAccountLinked", "getLinkedCustomerId", "submitCreditRequest",
                            "getMyCreditRequests", "getCreditRequestStatus");

            assertThat(call(client, "isTelegramAccountLinked", Map.of("chatId", "777")).isError()).isFalse();
            assertThat(text(call(client, "isTelegramAccountLinked", Map.of("chatId", "777")))).contains("false");
            assertThat(call(client, "submitCreditRequest",
                    Map.of("chatId", "777", "amount", 40000, "durationMonths", 24)).isError()).isTrue();

            assertThat(call(client, "linkTelegramAccount", Map.of("chatId", "777", "code", "WRONG1")).isError()).isTrue();
            assertThat(call(client, "linkTelegramAccount", Map.of("chatId", "777", "code", code.toLowerCase())).isError())
                    .isFalse();
            assertThat(call(client, "linkTelegramAccount", Map.of("chatId", "888", "code", code)).isError()).isTrue();
            assertThat(text(call(client, "getLinkedCustomerId", Map.of("chatId", "777")))).isEqualTo("2");
            assertThat(call(client, "getLinkedCustomerId", Map.of("chatId", "888")).isError()).isTrue();

            assertThat(call(client, "submitCreditRequest",
                    Map.of("chatId", "777", "amount", 10, "durationMonths", 24)).isError()).isTrue();
            McpSchema.CallToolResult submitted = call(client, "submitCreditRequest",
                    Map.of("chatId", "777", "amount", 40000, "durationMonths", 24));
            assertThat(submitted.isError()).isFalse();
            assertThat(text(submitted)).contains("\"channel\":\"TELEGRAM\"").contains("\"status\":\"PENDING\"");

            var saved = repository.findAll();
            assertThat(saved).hasSize(1);
            assertThat(saved.getFirst().getCustomerId()).isEqualTo(2L);
            assertThat(saved.getFirst().getChannel()).isEqualTo(Channel.TELEGRAM);

            String reference = saved.getFirst().getReference();
            assertThat(text(call(client, "getMyCreditRequests", Map.of("chatId", "777")))).contains(reference);
            assertThat(text(call(client, "getCreditRequestStatus", Map.of("chatId", "777", "reference", reference))))
                    .contains("PENDING");
            assertThat(call(client, "getMyCreditRequests", Map.of("chatId", "999")).isError()).isTrue();
        }
    }

    @Test
    void mcpEndpointRequiresTheAgentRole() {
        try (McpSyncClient client = client("client-token")) {
            assertThatThrownBy(client::initialize).isInstanceOf(RuntimeException.class);
        }
        try (McpSyncClient client = client("unknown")) {
            assertThatThrownBy(client::initialize).isInstanceOf(RuntimeException.class);
        }
    }

    private McpSyncClient client(String token) {
        var transport = HttpClientStreamableHttpTransport.builder("http://localhost:" + port)
                .httpRequestCustomizer((request, method, uri, body, context) ->
                        request.header("Authorization", "Bearer " + token))
                .build();
        return McpClient.sync(transport).requestTimeout(Duration.ofSeconds(10)).build();
    }

    private static McpSchema.CallToolResult call(McpSyncClient client, String tool, Map<String, Object> arguments) {
        return client.callTool(McpSchema.CallToolRequest.builder(tool).arguments(arguments).build());
    }

    private static String text(McpSchema.CallToolResult result) {
        return result.content().stream()
                .filter(McpSchema.TextContent.class::isInstance)
                .map(content -> ((McpSchema.TextContent) content).text())
                .reduce("", String::concat);
    }
}
