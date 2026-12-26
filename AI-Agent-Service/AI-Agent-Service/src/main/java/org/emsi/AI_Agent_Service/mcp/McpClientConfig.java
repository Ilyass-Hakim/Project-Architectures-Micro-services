package org.emsi.AI_Agent_Service.mcp;

import org.springframework.ai.mcp.McpToolFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;

@Configuration
public class McpClientConfig {

    public static final String CREDIT_SERVER = "credit-mcp-server";

    @Bean
    McpToolFilter mcpToolFilter() {
        return (connection, tool) -> connection.initializeResult() == null
                || !CREDIT_SERVER.equals(connection.initializeResult().serverInfo().name());
    }

    @Bean
    McpSyncHttpClientRequestCustomizer creditServerAuthorization(AgentTokenProvider tokenProvider,
            @Value("${spring.ai.mcp.client.streamable-http.connections.credit-service.url}") String creditUrl,
            @Value("${spring.ai.mcp.client.streamable-http.connections.credit-service.endpoint:/mcp}") String creditEndpoint) {
        String creditServer = creditUrl + creditEndpoint;
        return (request, method, endpoint, body, context) -> {
            if (endpoint.toString().startsWith(creditServer)) {
                request.header("Authorization", "Bearer " + tokenProvider.token());
            }
        };
    }
}
