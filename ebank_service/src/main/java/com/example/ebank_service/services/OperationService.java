package com.example.ebank_service.services;

import com.example.ebank_service.entities.BankAccount;
import com.example.ebank_service.entities.Operation;
import com.example.ebank_service.entities.OperationType;
import com.example.ebank_service.events.OperationEvent;
import com.example.ebank_service.exceptions.AccountNotFoundException;
import com.example.ebank_service.exceptions.InsufficientBalanceException;
import com.example.ebank_service.exceptions.InvalidOperationException;
import com.example.ebank_service.repositories.BankAccountRepository;
import com.example.ebank_service.repositories.OperationRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class OperationService {

    private final BankAccountRepository bankAccountRepository;
    private final OperationRepository operationRepository;
    private final ApplicationEventPublisher eventPublisher;

    public OperationService(BankAccountRepository bankAccountRepository, OperationRepository operationRepository,
                            ApplicationEventPublisher eventPublisher) {
        this.bankAccountRepository = bankAccountRepository;
        this.operationRepository = operationRepository;
        this.eventPublisher = eventPublisher;
    }

    /** Records a debit or credit, updates the balance and announces the operation once committed. */
    @Transactional
    public Operation record(String accountId, OperationType type, double amount, String description) {
        if (type == null) throw new InvalidOperationException("Le type d'opération est obligatoire (DEBIT ou CREDIT)");
        if (!(amount > 0)) throw new InvalidOperationException("Le montant doit être strictement positif");
        BankAccount account = bankAccountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
        if (type == OperationType.DEBIT && amount > account.getBalance()) {
            throw new InsufficientBalanceException(accountId, account.getBalance(), amount);
        }
        account.setBalance(type == OperationType.DEBIT ? account.getBalance() - amount : account.getBalance() + amount);
        bankAccountRepository.save(account);
        Operation operation = operationRepository.save(Operation.builder()
                .id(UUID.randomUUID().toString())
                .accountId(accountId)
                .type(type)
                .amount(amount)
                .occurredAt(Instant.now())
                .description(description)
                .build());
        eventPublisher.publishEvent(OperationEvent.from(operation));
        return operation;
    }

    @Transactional(readOnly = true)
    public List<Operation> history(String accountId) {
        if (!bankAccountRepository.existsById(accountId)) throw new AccountNotFoundException(accountId);
        return operationRepository.findByAccountIdOrderByOccurredAtDesc(accountId);
    }
}
