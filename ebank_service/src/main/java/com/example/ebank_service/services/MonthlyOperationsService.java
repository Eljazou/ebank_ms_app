package com.example.ebank_service.services;

import com.example.ebank_service.dto.MonthlyAccountOperations;
import com.example.ebank_service.entities.BankAccount;
import com.example.ebank_service.entities.Operation;
import com.example.ebank_service.entities.OperationType;
import com.example.ebank_service.exceptions.InvalidOperationException;
import com.example.ebank_service.feign.CustomerRestClient;
import com.example.ebank_service.model.Customer;
import com.example.ebank_service.repositories.BankAccountRepository;
import com.example.ebank_service.repositories.OperationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.*;

/** Reads, for one month, the accounts that recorded at least one operation, with those operations. */
@Service
public class MonthlyOperationsService {

    private final BankAccountRepository bankAccountRepository;
    private final OperationRepository operationRepository;
    private final CustomerRestClient customerRestClient;
    private final ZoneId zone = ZoneId.systemDefault();

    public MonthlyOperationsService(BankAccountRepository bankAccountRepository, OperationRepository operationRepository,
                                    CustomerRestClient customerRestClient) {
        this.bankAccountRepository = bankAccountRepository;
        this.operationRepository = operationRepository;
        this.customerRestClient = customerRestClient;
    }

    public static YearMonth parseMonth(String month) {
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new InvalidOperationException("Le mois doit être au format AAAA-MM (ex. 2026-11)");
        }
    }

    @Transactional(readOnly = true)
    public List<MonthlyAccountOperations> forMonth(String month) {
        YearMonth period = parseMonth(month);
        Instant start = period.atDay(1).atStartOfDay(zone).toInstant();
        Instant end = period.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant();

        Map<String, List<Operation>> inPeriod = new LinkedHashMap<>();
        Map<String, Double> netAfterPeriod = new HashMap<>();
        for (Operation op : operationRepository.findByOccurredAtGreaterThanEqualOrderByOccurredAtAsc(start)) {
            if (op.getOccurredAt().isBefore(end)) {
                inPeriod.computeIfAbsent(op.getAccountId(), id -> new ArrayList<>()).add(op);
            } else {
                netAfterPeriod.merge(op.getAccountId(), signed(op), Double::sum);
            }
        }

        Map<Long, Customer> customers = new HashMap<>();
        List<MonthlyAccountOperations> result = new ArrayList<>();
        for (Map.Entry<String, List<Operation>> entry : inPeriod.entrySet()) {
            Optional<BankAccount> found = bankAccountRepository.findById(entry.getKey());
            if (found.isEmpty()) continue;
            BankAccount account = found.get();
            Customer customer = customers.computeIfAbsent(account.getCustomerId(), this::customer);
            double balanceAtEnd = round(account.getBalance() - netAfterPeriod.getOrDefault(account.getId(), 0.0));
            result.add(new MonthlyAccountOperations(account.getId(), account.getType(), account.getCustomerId(),
                    customer.getName(), customer.getEmail(), period.toString(), balanceAtEnd, entry.getValue()));
        }
        result.sort(Comparator.comparing(MonthlyAccountOperations::accountId));
        return result;
    }

    private Customer customer(Long id) {
        try {
            return customerRestClient.getCustomerById(id);
        } catch (RuntimeException e) {
            return new Customer(id, null, null);
        }
    }

    static double signed(Operation op) {
        return op.getType() == OperationType.CREDIT ? op.getAmount() : -op.getAmount();
    }

    static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
