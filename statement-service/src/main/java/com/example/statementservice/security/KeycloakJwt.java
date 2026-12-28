package com.example.statementservice.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Lecture des jetons Keycloak : rôles du realm (claim realm_access.roles) mappés en ROLE_xxx. */
public final class KeycloakJwt {

    private KeycloakJwt() {
    }

    public static Converter<Jwt, AbstractAuthenticationToken> authenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(KeycloakJwt::realmRoles);
        converter.setPrincipalClaimName("preferred_username");
        return converter;
    }

    static Collection<GrantedAuthority> realmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }

    public static boolean hasRole(Jwt jwt, String role) {
        return realmRoles(jwt).stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + role));
    }

    /**
     * Adresse e-mail vérifiée du client : c'est elle qui rattache l'utilisateur Keycloak à son dossier client
     * (customer-service) et donc à ses comptes. Une adresse non vérifiée n'ouvre l'accès à aucun relevé.
     */
    public static String verifiedEmail(Jwt jwt) {
        Boolean verified = jwt.getClaimAsBoolean("email_verified");
        String email = jwt.getClaimAsString("email");
        return Boolean.TRUE.equals(verified) && email != null && !email.isBlank() ? email : null;
    }
}
