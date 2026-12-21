package com.example.creditservice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.time.Instant;

/** Association entre un chat Telegram et l'identité E-Bank qui l'a validée. */
@Entity
public class TelegramLink {

    @Id
    private String chatId;

    @Embedded
    private Owner owner;

    @Column(nullable = false)
    private Instant linkedAt;

    protected TelegramLink() {
    }

    public TelegramLink(String chatId, Owner owner, Instant linkedAt) {
        this.chatId = chatId;
        this.owner = owner;
        this.linkedAt = linkedAt;
    }

    public String getChatId() { return chatId; }
    public Owner getOwner() { return owner; }
    public Instant getLinkedAt() { return linkedAt; }
}
