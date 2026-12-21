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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OperationServiceTest {

    private static final String ACCOUNT_ID = "acc-1";

    @Mock BankAccountRepository bankAccountRepository;
    @Mock OperationRepository operationRepository;
    @Mock ApplicationEventPublisher eventPublisher;
    @InjectMocks OperationService operationService;

    private BankAccount account;

    @BeforeEach
    void setUp() {
        account = BankAccount.builder().id(ACCOUNT_ID).balance(500).build();
    }

    private void givenAccountExists() {
        when(bankAccountRepository.findById(ACCOUNT_ID)).thenReturn(Optional.of(account));
        when(operationRepository.save(any(Operation.class))).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void creditIncreasesBalanceAndPublishesEvent() {
        givenAccountExists();

        Operation operation = operationService.record(ACCOUNT_ID, OperationType.CREDIT, 200, "Salaire");

        assertThat(account.getBalance()).isEqualTo(700);
        verify(bankAccountRepository).save(account);
        ArgumentCaptor<OperationEvent> event = ArgumentCaptor.forClass(OperationEvent.class);
        verify(eventPublisher).publishEvent(event.capture());
        assertThat(event.getValue()).isEqualTo(new OperationEvent(operation.getId(), ACCOUNT_ID,
                OperationType.CREDIT, 200, operation.getOccurredAt().toString()));
    }

    @Test
    void debitDecreasesBalance() {
        givenAccountExists();

        Operation operation = operationService.record(ACCOUNT_ID, OperationType.DEBIT, 150, "Courses");

        assertThat(account.getBalance()).isEqualTo(350);
        assertThat(operation.getType()).isEqualTo(OperationType.DEBIT);
        assertThat(operation.getAmount()).isEqualTo(150);
        verify(eventPublisher).publishEvent(any(OperationEvent.class));
    }

    @Test
    void debitAboveBalanceIsRefusedWithoutSideEffects() {
        when(bankAccountRepository.findById(ACCOUNT_ID)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> operationService.record(ACCOUNT_ID, OperationType.DEBIT, 501, null))
                .isInstanceOf(InsufficientBalanceException.class);

        assertThat(account.getBalance()).isEqualTo(500);
        verify(operationRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void nonPositiveAmountIsRejected() {
        assertThatThrownBy(() -> operationService.record(ACCOUNT_ID, OperationType.CREDIT, 0, null))
                .isInstanceOf(InvalidOperationException.class);
        verifyNoInteractions(bankAccountRepository, eventPublisher);
    }

    @Test
    void unknownAccountIsReported() {
        when(bankAccountRepository.findById(ACCOUNT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> operationService.record(ACCOUNT_ID, OperationType.CREDIT, 10, null))
                .isInstanceOf(AccountNotFoundException.class);
        verifyNoInteractions(eventPublisher);
    }
}
