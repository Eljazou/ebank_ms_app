package com.example.statementservice.batch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Planification mensuelle : le 1er de chaque mois (par défaut à 2 h), relevés du mois écoulé. */
@Component
public class MonthlyStatementScheduler {

    private static final Logger log = LoggerFactory.getLogger(MonthlyStatementScheduler.class);

    private final StatementJobRunner runner;

    public MonthlyStatementScheduler(StatementJobRunner runner) {
        this.runner = runner;
    }

    @Scheduled(cron = "${ebank.statements.cron:0 0 2 1 * *}")
    public void generatePreviousMonth() {
        try {
            runner.run(runner.previousMonth());
        } catch (RuntimeException e) {
            log.error("Génération planifiée des relevés en échec : {}", e.getMessage());
        }
    }
}
