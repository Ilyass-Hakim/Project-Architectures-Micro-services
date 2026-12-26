package org.emsi.AI_Agent_Service.credit;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.emsi.AI_Agent_Service.mcp.McpClientConfig;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Component
public class CreditMcpClient {

    private final ObjectProvider<List<McpSyncClient>> clients;
    private final JsonMapper jsonMapper;

    public CreditMcpClient(ObjectProvider<List<McpSyncClient>> clients, JsonMapper jsonMapper) {
        this.clients = clients;
        this.jsonMapper = jsonMapper;
    }

    public void link(String chatId, String code) {
        call("linkTelegramAccount", Map.of("chatId", chatId, "code", code));
    }

    public Long linkedCustomerId(String chatId) {
        return Long.valueOf(call("getLinkedCustomerId", Map.of("chatId", chatId)).trim());
    }

    public boolean isLinked(String chatId) {
        return Boolean.parseBoolean(call("isTelegramAccountLinked", Map.of("chatId", chatId)).trim());
    }

    public CreditRequestView submit(String chatId, BigDecimal amount, int durationMonths) {
        String json = call("submitCreditRequest",
                Map.of("chatId", chatId, "amount", amount, "durationMonths", durationMonths));
        return jsonMapper.readValue(json, CreditRequestView.class);
    }

    public List<CreditRequestView> myRequests(String chatId) {
        String json = call("getMyCreditRequests", Map.of("chatId", chatId));
        return jsonMapper.readValue(json, new TypeReference<List<CreditRequestView>>() { });
    }

    public CreditRequestView status(String chatId, String reference) {
        String json = call("getCreditRequestStatus", Map.of("chatId", chatId, "reference", reference));
        return jsonMapper.readValue(json, CreditRequestView.class);
    }

    private String call(String tool, Map<String, Object> arguments) {
        McpSchema.CallToolResult result = creditServer()
                .callTool(McpSchema.CallToolRequest.builder(tool).arguments(arguments).build());
        String text = result.content().stream()
                .filter(McpSchema.TextContent.class::isInstance)
                .map(content -> ((McpSchema.TextContent) content).text())
                .reduce("", String::concat);
        if (Boolean.TRUE.equals(result.isError())) {
            throw new CreditToolException(text);
        }
        return text;
    }

    private McpSyncClient creditServer() {
        List<McpSyncClient> available = clients.getIfAvailable(List::of);
        return available.stream()
                .filter(client -> client.getServerInfo() != null
                        && McpClientConfig.CREDIT_SERVER.equals(client.getServerInfo().name()))
                .findFirst()
                .orElseThrow(() -> new CreditToolException("Credit service is not available"));
    }
}
