package com.example.statementservice.batch;

import com.example.statementservice.domain.Statement;
import com.example.statementservice.domain.StatementRepository;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Clock;

/** Job Spring Batch « monthlyStatementJob » : lecture -> calcul -> écriture, par paquets de 10 comptes. */
@Configuration
public class StatementJobConfig {

    public static final String JOB_NAME = "monthlyStatementJob";
    public static final String MONTH_PARAM = "month";

    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    @StepScope
    AccountOperationsReader accountOperationsReader(EbankOperationsClient client,
                                                    @Value("#{jobParameters['month']}") String month) {
        return new AccountOperationsReader(client, month);
    }

    @Bean
    StatementProcessor statementProcessor(Clock clock) {
        return new StatementProcessor(clock);
    }

    @Bean
    StatementWriter statementWriter(StatementRepository repository) {
        return new StatementWriter(repository);
    }

    @Bean
    Step generateStatementsStep(JobRepository jobRepository, PlatformTransactionManager transactionManager,
                                AccountOperationsReader reader, StatementProcessor processor, StatementWriter writer) {
        return new StepBuilder("generateStatementsStep", jobRepository)
                .<MonthlyAccountOperations, Statement>chunk(10).transactionManager(transactionManager)
                .reader(reader)
                .processor(processor)
                .writer(writer)
                .build();
    }

    @Bean
    Job monthlyStatementJob(JobRepository jobRepository, Step generateStatementsStep) {
        return new JobBuilder(JOB_NAME, jobRepository)
                .start(generateStatementsStep)
                .build();
    }
}
