package com.example.statementservice.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Relevé mensuel d'un compte. La contrainte d'unicité (compte, mois) garantit qu'un même relevé
 * n'existe qu'une fois, même si le job est relancé pour le même mois.
 */
@Entity
@Table(name = "statement", uniqueConstraints = @UniqueConstraint(name = "uk_statement_account_period",
        columnNames = {"account_id", "period"}))
public class Statement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private String accountId;
    /** Mois couvert, au format AAAA-MM. */
    @Column(name = "period", nullable = false, length = 7)
    private String period;
    private String accountType;
    private long customerId;
    private String customerName;
    private String customerEmail;

    private double openingBalance;
    private double closingBalance;
    private double totalDebits;
    private double totalCredits;
    private int operationCount;
    private Instant generatedAt;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "statement_line", joinColumns = @JoinColumn(name = "statement_id"))
    @OrderBy("occurredAt ASC")
    private List<StatementLine> lines = new ArrayList<>();

    protected Statement() {
    }

    public Statement(String accountId, String period) {
        this.accountId = accountId;
        this.period = period;
    }

    /** Recopie le contenu d'un relevé recalculé (relance du job pour le même mois). */
    public void replaceContentWith(Statement other) {
        this.accountType = other.accountType;
        this.customerId = other.customerId;
        this.customerName = other.customerName;
        this.customerEmail = other.customerEmail;
        this.openingBalance = other.openingBalance;
        this.closingBalance = other.closingBalance;
        this.totalDebits = other.totalDebits;
        this.totalCredits = other.totalCredits;
        this.operationCount = other.operationCount;
        this.generatedAt = other.generatedAt;
        this.lines.clear();
        this.lines.addAll(other.lines);
    }

    public Long getId() { return id; }
    public String getAccountId() { return accountId; }
    public String getPeriod() { return period; }
    public String getAccountType() { return accountType; }
    public void setAccountType(String accountType) { this.accountType = accountType; }
    public long getCustomerId() { return customerId; }
    public void setCustomerId(long customerId) { this.customerId = customerId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }
    public double getOpeningBalance() { return openingBalance; }
    public void setOpeningBalance(double openingBalance) { this.openingBalance = openingBalance; }
    public double getClosingBalance() { return closingBalance; }
    public void setClosingBalance(double closingBalance) { this.closingBalance = closingBalance; }
    public double getTotalDebits() { return totalDebits; }
    public void setTotalDebits(double totalDebits) { this.totalDebits = totalDebits; }
    public double getTotalCredits() { return totalCredits; }
    public void setTotalCredits(double totalCredits) { this.totalCredits = totalCredits; }
    public int getOperationCount() { return operationCount; }
    public void setOperationCount(int operationCount) { this.operationCount = operationCount; }
    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }
    public List<StatementLine> getLines() { return lines; }
}
