package com.example.statementservice.batch;

import org.springframework.batch.infrastructure.item.ItemReader;

import java.util.Iterator;

/**
 * ItemReader : récupère les comptes ayant au moins une opération sur le mois passé en paramètre, avec leurs
 * opérations. Les données sont chargées au premier appel puis rendues compte par compte.
 */
public class AccountOperationsReader implements ItemReader<MonthlyAccountOperations> {

    private final EbankOperationsClient client;
    private final String month;
    private Iterator<MonthlyAccountOperations> iterator;

    public AccountOperationsReader(EbankOperationsClient client, String month) {
        this.client = client;
        this.month = month;
    }

    @Override
    public MonthlyAccountOperations read() {
        if (iterator == null) {
            iterator = client.monthlyOperations(month).stream()
                    .filter(item -> item.operations() != null && !item.operations().isEmpty())
                    .iterator();
        }
        return iterator.hasNext() ? iterator.next() : null;
    }
}
