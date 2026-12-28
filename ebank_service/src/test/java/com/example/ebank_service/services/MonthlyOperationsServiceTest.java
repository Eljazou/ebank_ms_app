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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MonthlyOperationsServiceTest {

    @Mock BankAccountRepository bankAccountRepository;
    @Mock OperationRepository operationRepository;
    @Mock CustomerRestClient customerRestClient;
    @InjectMocks MonthlyOperationsService service;

    private static Operation op(String id, String account, OperationType type, double amount, YearMonth month, int day) {
        return Operation.builder().id(id).accountId(account).type(type).amount(amount)
                .occurredAt(month.atDay(day).atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant()).build();
    }

    @Test
    void returnsOperationsOfTheMonthAndBalanceAtTheEndOfTheMonth() {
        YearMonth nov = YearMonth.of(2026, 11);
        when(operationRepository.findByOccurredAtGreaterThanEqualOrderByOccurredAtAsc(any())).thenReturn(List.of(
                op("o1", "acc-1", OperationType.CREDIT, 1000, nov, 5),
                op("o2", "acc-1", OperationType.DEBIT, 200, nov, 20),
                // après la fin du mois : ne figure pas sur le relevé mais sert au solde de fin de mois
                op("o3", "acc-1", OperationType.DEBIT, 300, nov.plusMonths(1), 2)));
        when(bankAccountRepository.findById("acc-1")).thenReturn(Optional.of(
                BankAccount.builder().id("acc-1").balance(2000).type("CURRENT-ACCOUNT").customerId(1).build()));
        when(customerRestClient.getCustomerById(1L)).thenReturn(new Customer(1L, "Sara Alaoui", "client1@ebank.local"));

        List<MonthlyAccountOperations> result = service.forMonth("2026-11");

        assertThat(result).hasSize(1);
        MonthlyAccountOperations acc = result.get(0);
        assertThat(acc.operations()).extracting(Operation::getId).containsExactly("o1", "o2");
        assertThat(acc.balanceAtPeriodEnd()).isEqualTo(2300);
        assertThat(acc.customerEmail()).isEqualTo("client1@ebank.local");
    }

    @Test
    void rejectsBadMonth() {
        assertThatThrownBy(() -> service.forMonth("11/2026")).isInstanceOf(InvalidOperationException.class);
    }
}
