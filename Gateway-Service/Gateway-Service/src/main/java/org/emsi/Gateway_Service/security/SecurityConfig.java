package org.emsi.Gateway_Service.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    static final String[] SECURED_PATHS = {
            "/api/credits/**", "/api/analytics/**", "/api/statements/**", "/credit-service/**", "/analytics-service/**",
            "/statement-service/**", "/mcp/credit", "/api/transfers/**"
    };

    static final String[] ACCOUNT_PATHS = {"/api/bankAccounts/**", "/bankAccounts/**", "/ebank-service/**"};

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        ServerBearerTokenAuthenticationConverter bearerToken = new ServerBearerTokenAuthenticationConverter();
        bearerToken.setAllowUriQueryParameter(true);
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers(SECURED_PATHS).authenticated()
                        .pathMatchers(HttpMethod.POST, ACCOUNT_PATHS).authenticated()
                        .pathMatchers(HttpMethod.PUT, ACCOUNT_PATHS).authenticated()
                        .pathMatchers(HttpMethod.PATCH, ACCOUNT_PATHS).authenticated()
                        .pathMatchers(HttpMethod.DELETE, ACCOUNT_PATHS).authenticated()
                        .anyExchange().permitAll())
                .oauth2ResourceServer(oauth -> oauth
                        .bearerTokenConverter(bearerToken)
                        .jwt(Customizer.withDefaults()))
                .build();
    }
}
