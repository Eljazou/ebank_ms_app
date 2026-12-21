package com.example.creditservice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Identité vérifiée d'un client, telle que Keycloak l'a émise (claim "sub" du jeton).
 * Elle n'est jamais fournie par le client lui-même.
 */
@Embeddable
public record Owner(
        @Column(name = "owner_id", nullable = false) String id,
        @Column(name = "owner_username", nullable = false) String username,
        @Column(name = "owner_name") String fullName) {
}
