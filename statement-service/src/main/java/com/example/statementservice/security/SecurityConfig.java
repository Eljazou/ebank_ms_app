package com.example.statementservice.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/** Droits appliqués côté serveur, quel que soit le chemin d'appel (gateway ou appel direct). */
@Configuration
public class SecurityConfig {

    static final String CLIENT = "CLIENT";
    static final String CONSEILLER = "CONSEILLER";
    static final String BOT = "BOT";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers(HttpMethod.GET, "/statements/mine").hasRole(CLIENT)
                        // consultation depuis Telegram : outil MCP du credit-service (jeton du bot), e-mail du lien vérifié
                        .requestMatchers(HttpMethod.GET, "/statements/customer").hasRole(BOT)
                        .requestMatchers("/statements/jobs/**").hasRole(CONSEILLER)
                        .requestMatchers(HttpMethod.GET, "/statements").hasRole(CONSEILLER)
                        // propriétaire ou conseiller : vérifié dans le contrôleur
                        .requestMatchers(HttpMethod.GET, "/statements/*", "/statements/*/pdf").hasAnyRole(CLIENT, CONSEILLER)
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt
                        .jwtAuthenticationConverter(KeycloakJwt.authenticationConverter())));
        return http.build();
    }
}
