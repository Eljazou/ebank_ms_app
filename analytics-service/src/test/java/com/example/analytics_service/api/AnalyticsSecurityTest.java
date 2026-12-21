package com.example.analytics_service.api;

import com.example.analytics_service.security.KeycloakRealmRoleConverter;
import com.example.analytics_service.security.SecurityConfig;
import com.example.analytics_service.streams.AnalyticsQueryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AnalyticsController.class)
@Import(SecurityConfig.class)
class AnalyticsSecurityTest {

    @Autowired MockMvc mvc;
    @MockitoBean AnalyticsQueryService queryService;
    @MockitoBean SnapshotBroadcaster broadcaster;
    @MockitoBean JwtDecoder jwtDecoder;

    @Test
    void rejectsAnonymousCalls() throws Exception {
        mvc.perform(get("/analytics/summary")).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsClients() throws Exception {
        mvc.perform(get("/analytics/summary").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void allowsAdvisors() throws Exception {
        when(queryService.summary()).thenReturn(new Summary(1, 3, 50, 100, 50));

        mvc.perform(get("/analytics/summary").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CONSEILLER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.operations").value(3))
                .andExpect(jsonPath("$.net").value(50.0));
    }

    @Test
    void mapsKeycloakRealmRolesFromTheToken() throws Exception {
        when(queryService.accounts()).thenReturn(List.of());

        mvc.perform(get("/analytics/accounts").with(jwt()
                        .jwt(token -> token.claim("realm_access", Map.of("roles", List.of("CONSEILLER"))))
                        .authorities(new KeycloakRealmRoleConverter())))
                .andExpect(status().isOk());
    }
}
