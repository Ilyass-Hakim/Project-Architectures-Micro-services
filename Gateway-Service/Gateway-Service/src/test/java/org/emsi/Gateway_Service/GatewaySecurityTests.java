package org.emsi.Gateway_Service;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

import reactor.core.publisher.Mono;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "DISCOVERY_ENABLED=false")
class GatewaySecurityTests {

    @TestConfiguration
    static class TestTokens {
        @Bean
        ReactiveJwtDecoder jwtDecoder() {
            return token -> "valid-token".equals(token)
                    ? Mono.just(Jwt.withTokenValue(token).header("alg", "none")
                            .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300))
                            .claim("preferred_username", "imane")
                            .claim("realm_access", Map.of("roles", List.of("CLIENT")))
                            .build())
                    : Mono.error(new BadJwtException("Invalid token"));
        }
    }

    @Value("${local.server.port}")
    private int port;

    @Test
    void securedRoutesRejectMissingOrInvalidTokens() throws Exception {
        assertThat(get("/api/credits/me", null).statusCode()).isEqualTo(401);
        assertThat(get("/api/analytics/accounts", null).statusCode()).isEqualTo(401);
        assertThat(get("/credit-service/mcp", null).statusCode()).isEqualTo(401);
        assertThat(get("/mcp/credit", null).statusCode()).isEqualTo(401);
        assertThat(get("/api/statements/me", null).statusCode()).isEqualTo(401);
        assertThat(get("/api/credits/me", "forged-token").statusCode()).isEqualTo(401);
        assertThat(get("/api/transfers/me", null).statusCode()).isEqualTo(401);
        assertThat(send("POST", "/api/transfers", null).statusCode()).isEqualTo(401);
        assertThat(send("POST", "/api/bankAccounts/any/operations", null).statusCode()).isEqualTo(401);
        assertThat(send("DELETE", "/api/bankAccounts/any", null).statusCode()).isEqualTo(401);
        assertThat(send("POST", "/bankAccounts", "forged-token").statusCode()).isEqualTo(401);
    }

    @Test
    void validTokenIsAcceptedAndForwarded() throws Exception {
        assertThat(get("/api/credits/me", "valid-token").statusCode()).isNotEqualTo(401);
        assertThat(get("/api/analytics/stream?access_token=valid-token", null).statusCode()).isNotEqualTo(401);
    }

    @Test
    void publicRoutesStayOpen() throws Exception {
        assertThat(get("/api/customers", null).statusCode()).isNotEqualTo(401);
        assertThat(get("/mcp/customer", null).statusCode()).isNotEqualTo(401);
        assertThat(get("/actuator/health", null).statusCode()).isNotEqualTo(401);
        assertThat(get("/api/bankAccounts", null).statusCode()).isNotEqualTo(401);
        assertThat(send("POST", "/api/bankAccounts/any/operations", "valid-token").statusCode()).isNotEqualTo(401);
    }

    private HttpResponse<String> send(String method, String path, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString("{}"));
        if (token != null) request.header("Authorization", "Bearer " + token);
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET();
        if (token != null) request.header("Authorization", "Bearer " + token);
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
