package com.example.ebank_service.services;

import com.example.ebank_service.entities.BankAccount;
import com.example.ebank_service.entities.Operation;
import com.example.ebank_service.entities.OperationType;
import com.example.ebank_service.repositories.BankAccountRepository;
import com.example.ebank_service.repositories.OperationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

/**
 * Fictitious history for the demo of the monthly statements: a few debits and credits on every account during
 * the previous months (property {@code ebank.demo.history-months}, 0 to disable). Balances are updated so that
 * opening and closing balances of each statement stay consistent. No Kafka event is published for this history.
 */
@Component
public class HistoryDemoSeeder {

    private static final Logger log = LoggerFactory.getLogger(HistoryDemoSeeder.class);
    private static final String[] DEBITS = {"Paiement carte - supermarché", "Facture électricité", "Retrait DAB",
            "Abonnement téléphone", "Paiement carte - restaurant", "Loyer"};
    private static final String[] CREDITS = {"Virement salaire", "Virement reçu", "Remboursement", "Dépôt espèces"};

    private final BankAccountRepository bankAccountRepository;
    private final OperationRepository operationRepository;
    private final int months;

    public HistoryDemoSeeder(BankAccountRepository bankAccountRepository, OperationRepository operationRepository,
                             @Value("${ebank.demo.history-months:2}") int months) {
        this.bankAccountRepository = bankAccountRepository;
        this.operationRepository = operationRepository;
        this.months = months;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seed() {
        if (months <= 0 || operationRepository.count() > 0) return;
        ZoneId zone = ZoneId.systemDefault();
        YearMonth current = YearMonth.now(zone);
        Random random = new Random(42);
        int created = 0;
        List<BankAccount> accounts = new ArrayList<>(bankAccountRepository.findAll());
        accounts.sort(Comparator.comparing(BankAccount::getId));
        for (BankAccount account : accounts) {
            double balance = account.getBalance();
            for (int m = months; m >= 1; m--) {
                YearMonth period = current.minusMonths(m);
                int count = 3 + random.nextInt(5);
                List<Instant> dates = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    LocalDateTime at = period.atDay(1 + random.nextInt(period.lengthOfMonth()))
                            .atTime(8 + random.nextInt(12), random.nextInt(60));
                    dates.add(at.atZone(zone).toInstant());
                }
                Collections.sort(dates);
                for (Instant at : dates) {
                    double amount = Math.round((50 + random.nextDouble() * 4000) * 100) / 100.0;
                    OperationType type = random.nextInt(100) < 55 && amount <= balance ? OperationType.DEBIT : OperationType.CREDIT;
                    balance += type == OperationType.CREDIT ? amount : -amount;
                    String[] labels = type == OperationType.DEBIT ? DEBITS : CREDITS;
                    operationRepository.save(Operation.builder()
                            .id(UUID.randomUUID().toString())
                            .accountId(account.getId())
                            .type(type)
                            .amount(amount)
                            .occurredAt(at)
                            .description(labels[random.nextInt(labels.length)])
                            .build());
                    created++;
                }
            }
            account.setBalance(Math.round(balance * 100) / 100.0);
            bankAccountRepository.save(account);
        }
        log.info("Historique fictif : {} opérations créées sur les {} derniers mois", created, months);
    }
}
