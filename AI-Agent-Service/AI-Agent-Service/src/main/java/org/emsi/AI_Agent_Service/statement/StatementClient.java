package org.emsi.AI_Agent_Service.statement;

import java.util.List;
import java.util.Optional;

import org.emsi.AI_Agent_Service.mcp.AgentTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class StatementClient {

    private final RestClient restClient;
    private final AgentTokenProvider tokenProvider;

    public StatementClient(AgentTokenProvider tokenProvider, @Value("${agent.statements.url}") String baseUrl) {
        this.restClient = RestClient.create(baseUrl);
        this.tokenProvider = tokenProvider;
    }

    public List<StatementView> statementsOf(Long customerId, String period) {
        return restClient.get()
                .uri(uri -> uri.path("/api/statements/customer/{customerId}")
                        .queryParamIfPresent("period", Optional.ofNullable(period))
                        .build(customerId))
                .header("Authorization", "Bearer " + tokenProvider.token())
                .retrieve()
                .body(new ParameterizedTypeReference<List<StatementView>>() { });
    }
}
