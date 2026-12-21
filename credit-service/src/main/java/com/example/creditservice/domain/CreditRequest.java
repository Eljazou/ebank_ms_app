package com.example.creditservice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "credit_request", indexes = {
        @Index(name = "idx_credit_owner", columnList = "owner_id"),
        @Index(name = "idx_credit_created", columnList = "createdAt")
})
public class CreditRequest {

    @Id
    @GeneratedValue
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String reference;

    @Embedded
    private Owner owner;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private int durationMonths;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CreditStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Channel channel;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant decidedAt;

    @Column(length = 500)
    private String decisionReason;

    private String decidedBy;

    @Version
    private long version;

    protected CreditRequest() {
    }

    public CreditRequest(String reference, Owner owner, BigDecimal amount, int durationMonths,
                         Channel channel, Instant createdAt) {
        this.reference = reference;
        this.owner = owner;
        this.amount = amount;
        this.durationMonths = durationMonths;
        this.channel = channel;
        this.createdAt = createdAt;
        this.status = CreditStatus.EN_ATTENTE;
    }

    /**
     * Enregistre la décision du conseiller. Une demande déjà traitée garde sa décision :
     * toute nouvelle tentative est refusée.
     */
    public void decide(CreditStatus decision, String reason, String advisor, Instant at) {
        if (decision == CreditStatus.EN_ATTENTE) {
            throw new IllegalArgumentException("Une décision doit être Acceptée ou Refusée");
        }
        if (isDecided()) {
            throw new IllegalStateException("La demande " + reference + " a déjà été traitée (" + status.label() + ")");
        }
        this.status = decision;
        this.decisionReason = reason;
        this.decidedBy = advisor;
        this.decidedAt = at;
    }

    public boolean isDecided() {
        return status != CreditStatus.EN_ATTENTE;
    }

    public boolean isOwnedBy(String userId) {
        return owner.id().equals(userId);
    }

    public Long getId() { return id; }
    public String getReference() { return reference; }
    public Owner getOwner() { return owner; }
    public BigDecimal getAmount() { return amount; }
    public int getDurationMonths() { return durationMonths; }
    public CreditStatus getStatus() { return status; }
    public Channel getChannel() { return channel; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public String getDecisionReason() { return decisionReason; }
    public String getDecidedBy() { return decidedBy; }
}
