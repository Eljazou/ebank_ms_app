package com.example.creditservice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.time.Instant;

/**
 * Code à usage unique généré dans une session Angular authentifiée.
 * Le client l'envoie au bot Telegram, ce qui prouve qu'il contrôle les deux comptes.
 */
@Entity
public class LinkCode {

    @Id
    @Column(length = 12)
    private String code;

    @Embedded
    private Owner owner;

    @Column(nullable = false)
    private Instant expiresAt;

    protected LinkCode() {
    }

    public LinkCode(String code, Owner owner, Instant expiresAt) {
        this.code = code;
        this.owner = owner;
        this.expiresAt = expiresAt;
    }

    public boolean isExpired(Instant now) {
        return now.isAfter(expiresAt);
    }

    public String getCode() { return code; }
    public Owner getOwner() { return owner; }
    public Instant getExpiresAt() { return expiresAt; }
}
