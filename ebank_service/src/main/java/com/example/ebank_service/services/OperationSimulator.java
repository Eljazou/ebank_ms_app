package com.example.ebank_service.services;

import com.example.ebank_service.entities.BankAccount;
import com.example.ebank_service.entities.Operation;
import com.example.ebank_service.entities.OperationType;
import com.example.ebank_service.exceptions.InvalidOperationException;
import com.example.ebank_service.repositories.BankAccountRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;

/** Demo generator: random debits and credits on existing accounts, each one recorded in its own transaction. */
@Service
public class OperationSimulator {

    static final int MAX_COUNT = 100;

    private final BankAccountRepository bankAccountRepository;
    private final OperationService operationService;

    public OperationSimulator(BankAccountRepository bankAccountRepository, OperationService operationService) {
        this.bankAccountRepository = bankAccountRepository;
        this.operationService = operationService;
    }

    public List<Operation> simulate(int count) {
        if (count < 1 || count > MAX_COUNT) {
            throw new InvalidOperationException("count doit être compris entre 1 et " + MAX_COUNT);
        }
        List<String> accountIds = bankAccountRepository.findAll().stream().map(BankAccount::getId).toList();
        if (accountIds.isEmpty()) throw new InvalidOperationException("Aucun compte bancaire disponible");
        return IntStream.range(0, count)
                .mapToObj(i -> randomOperation(accountIds.get(ThreadLocalRandom.current().nextInt(accountIds.size()))))
                .toList();
    }

    private Operation randomOperation(String accountId) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double amount = Math.round(random.nextDouble(10, 2000) * 100) / 100.0;
        double balance = bankAccountRepository.findById(accountId).map(BankAccount::getBalance).orElse(0.0);
        OperationType type = random.nextBoolean() && amount <= balance ? OperationType.DEBIT : OperationType.CREDIT;
        String description = type == OperationType.DEBIT ? "Paiement simulé" : "Virement reçu simulé";
        return operationService.record(accountId, type, amount, description);
    }
}
