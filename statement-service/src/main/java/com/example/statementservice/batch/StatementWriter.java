package com.example.statementservice.batch;

import com.example.statementservice.domain.Statement;
import com.example.statementservice.domain.StatementRepository;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ItemWriter;

/**
 * ItemWriter : enregistre les relevés en garantissant leur unicité par compte et par mois. Si le relevé existe
 * déjà (job relancé pour le même mois), il est mis à jour au lieu d'être dupliqué ; la contrainte d'unicité de
 * la base est la seconde garantie.
 */
public class StatementWriter implements ItemWriter<Statement> {

    private final StatementRepository repository;

    public StatementWriter(StatementRepository repository) {
        this.repository = repository;
    }

    @Override
    public void write(Chunk<? extends Statement> chunk) {
        for (Statement computed : chunk) {
            Statement target = repository.findByAccountIdAndPeriod(computed.getAccountId(), computed.getPeriod())
                    .map(existing -> {
                        existing.replaceContentWith(computed);
                        return existing;
                    })
                    .orElse(computed);
            repository.save(target);
        }
    }
}
