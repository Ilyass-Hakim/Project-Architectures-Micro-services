package org.emsi.Credit_Service.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

import jakarta.servlet.DispatcherType;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html",
                                "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/mcp", "/mcp/**").hasRole("AGENT")
                        .requestMatchers("/api/credits/telegram/**").hasRole("CLIENT")
                        .requestMatchers(HttpMethod.POST, "/api/credits").hasRole("CLIENT")
                        .requestMatchers(HttpMethod.GET, "/api/credits/me").hasRole("CLIENT")
                        .requestMatchers(HttpMethod.GET, "/api/credits", "/api/credits/stats",
                                "/api/credits/customer/**").hasRole("ADVISOR")
                        .requestMatchers(HttpMethod.POST, "/api/credits/*/decision").hasRole("ADVISOR")
                        .requestMatchers(HttpMethod.GET, "/api/credits/*").hasAnyRole("CLIENT", "ADVISOR")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(new KeycloakJwtConverter())))
                .build();
    }
}
