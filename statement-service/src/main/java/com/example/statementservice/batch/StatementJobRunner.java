package com.example.statementservice.batch;

import com.example.statementservice.domain.StatementRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;

/** Lance le job pour un mois donné (planification mensuelle ou demande du conseiller). */
@Service
public class StatementJobRunner {

    private static final Logger log = LoggerFactory.getLogger(StatementJobRunner.class);

    private final JobOperator jobOperator;
    private final Job monthlyStatementJob;
    private final StatementRepository repository;
    private final Clock clock;

    public StatementJobRunner(JobOperator jobOperator, Job monthlyStatementJob, StatementRepository repository,
                              Clock clock) {
        this.jobOperator = jobOperator;
        this.monthlyStatementJob = monthlyStatementJob;
        this.repository = repository;
        this.clock = clock;
    }

    public static YearMonth parseMonth(String month) {
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new IllegalArgumentException("Le mois doit être au format AAAA-MM (ex. 2026-11)");
        }
    }

    /** Mois précédent, celui que traite l'exécution planifiée du 1er de chaque mois. */
    public YearMonth previousMonth() {
        return YearMonth.now(clock).minusMonths(1);
    }

    public synchronized JobRunResult run(YearMonth month) {
        if (!month.isBefore(YearMonth.now(clock).plusMonths(1))) {
            throw new IllegalArgumentException("Impossible de générer les relevés d'un mois futur");
        }
        String period = month.toString();
        long before = repository.countByPeriod(period);
        // "run.at" rend chaque lancement unique : on peut relancer un mois déjà traité, l'écriture évite les doublons
        JobParameters parameters = new JobParametersBuilder()
                .addString(StatementJobConfig.MONTH_PARAM, period)
                .addLong("run.at", clock.millis())
                .toJobParameters();
        try {
            JobExecution execution = jobOperator.start(monthlyStatementJob, parameters);
            if (execution.getStatus() != BatchStatus.COMPLETED) {
                throw new IllegalStateException("statut " + execution.getStatus() + " "
                        + execution.getAllFailureExceptions().stream().map(Throwable::getMessage).toList());
            }
            long read = 0;
            long written = 0;
            for (StepExecution step : execution.getStepExecutions()) {
                read += step.getReadCount();
                written += step.getWriteCount();
            }
            long after = repository.countByPeriod(period);
            long created = after - before;
            JobRunResult result = new JobRunResult(execution.getId(), period, execution.getStatus().name(),
                    read, written, created, written - created, after);
            log.info("Relevés {} : {}", period, result);
            return result;
        } catch (IllegalStateException e) {
            throw new IllegalStateException("Échec du job de relevés pour " + period + " : " + e.getMessage(), e);
        } catch (Exception e) {
            throw new IllegalStateException("Échec du job de relevés pour " + period + " : " + e.getMessage(), e);
        }
    }

    public record JobRunResult(Long executionId, String month, String status, long accountsRead,
                               long statementsWritten, long created, long updated, long totalForMonth) {
    }
}
