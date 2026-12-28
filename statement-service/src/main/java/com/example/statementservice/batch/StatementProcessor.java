package com.example.statementservice.batch;

import com.example.statementservice.domain.OperationType;
import com.example.statementservice.domain.Statement;
import com.example.statementservice.domain.StatementLine;
import org.springframework.batch.infrastructure.item.ItemProcessor;

import java.time.Clock;
import java.util.Comparator;

/**
 * ItemProcessor : calcule les totaux des débits et des crédits, le solde de clôture (solde du compte à la fin du
 * mois) et le solde d'ouverture (clôture - crédits + débits), et prépare un relevé par compte.
 */
public class StatementProcessor implements ItemProcessor<MonthlyAccountOperations, Statement> {

    private final Clock clock;

    public StatementProcessor(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Statement process(MonthlyAccountOperations item) {
        Statement statement = new Statement(item.accountId(), item.month());
        statement.setAccountType(item.accountType());
        statement.setCustomerId(item.customerId());
        statement.setCustomerName(item.customerName());
        statement.setCustomerEmail(item.customerEmail());

        double debits = 0;
        double credits = 0;
        var operations = item.operations().stream()
                .sorted(Comparator.comparing(MonthlyAccountOperations.Operation::occurredAt))
                .toList();
        for (var op : operations) {
            OperationType type = OperationType.valueOf(op.type());
            if (type == OperationType.DEBIT) debits += op.amount();
            else credits += op.amount();
            statement.getLines().add(new StatementLine(op.id(), op.occurredAt(), type, op.amount(), op.description()));
        }
        double closing = round(item.balanceAtPeriodEnd());
        statement.setTotalDebits(round(debits));
        statement.setTotalCredits(round(credits));
        statement.setClosingBalance(closing);
        statement.setOpeningBalance(round(closing - credits + debits));
        statement.setOperationCount(operations.size());
        statement.setGeneratedAt(clock.instant());
        return statement;
    }

    static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
