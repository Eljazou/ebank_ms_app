package com.example.creditservice.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Les droits sont appliqués ici, côté serveur, quelle que soit la façon dont l'API est appelée
 * (gateway, appel direct, bot).
 */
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
                        .requestMatchers("/mcp/**").hasRole(BOT)
                        .requestMatchers(HttpMethod.POST, "/credits").hasRole(CLIENT)
                        .requestMatchers(HttpMethod.GET, "/credits/mine").hasRole(CLIENT)
                        .requestMatchers(HttpMethod.GET, "/credits/stats").hasRole(CONSEILLER)
                        .requestMatchers(HttpMethod.POST, "/credits/*/accept", "/credits/*/refuse").hasRole(CONSEILLER)
                        .requestMatchers(HttpMethod.GET, "/credits").hasRole(CONSEILLER)
                        .requestMatchers(HttpMethod.GET, "/credits/*").hasAnyRole(CLIENT, CONSEILLER)
                        .requestMatchers("/telegram/**").hasRole(CLIENT)
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt
                        .jwtAuthenticationConverter(KeycloakJwt.authenticationConverter())));
        return http.build();
    }
}
