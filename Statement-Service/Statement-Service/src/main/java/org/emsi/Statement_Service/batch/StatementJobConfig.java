package org.emsi.Statement_Service.batch;

import java.time.LocalDateTime;
import java.time.YearMonth;

import org.emsi.Statement_Service.clients.EBankRestClient;
import org.emsi.Statement_Service.entities.BankStatement;
import org.emsi.Statement_Service.model.AccountActivity;
import org.emsi.Statement_Service.repository.BankStatementRepository;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.batch.infrastructure.item.ItemReader;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class StatementJobConfig {

    public static final String JOB_NAME = "monthlyStatementJob";

    @Bean
    Job monthlyStatementJob(JobRepository jobRepository, Step statementStep, Step cleanupStep) {
        return new JobBuilder(JOB_NAME, jobRepository).start(statementStep).next(cleanupStep).build();
    }

    @Bean
    Step cleanupStep(JobRepository jobRepository, PlatformTransactionManager transactionManager, Tasklet obsoleteStatementsCleanup) {
        return new StepBuilder("cleanupStep", jobRepository).tasklet(obsoleteStatementsCleanup, transactionManager).build();
    }

    @Bean
    @StepScope
    Tasklet obsoleteStatementsCleanup(BankStatementRepository repository, @Value("#{jobParameters['period']}") String period) {
        return (contribution, context) -> {
            LocalDateTime jobStart = context.getStepContext().getStepExecution().getJobExecution().getStartTime();
            repository.deleteByPeriodAndGeneratedAtBefore(period, jobStart);
            return RepeatStatus.FINISHED;
        };
    }

    @Bean
    Step statementStep(JobRepository jobRepository, PlatformTransactionManager transactionManager,
                       ItemReader<AccountActivity> activityReader,
                       ItemProcessor<AccountActivity, BankStatement> statementProcessor,
                       ItemWriter<BankStatement> statementWriter,
                       @Value("${statements.chunk-size:10}") int chunkSize) {
        return new StepBuilder("statementStep", jobRepository)
                .<AccountActivity, BankStatement>chunk(chunkSize)
                .transactionManager(transactionManager)
                .reader(activityReader)
                .processor(statementProcessor)
                .writer(statementWriter)
                .build();
    }

    @Bean
    @StepScope
    ItemReader<AccountActivity> activityReader(EBankRestClient ebank, @Value("#{jobParameters['period']}") String period) {
        return new MonthlyActivityReader(ebank, YearMonth.parse(period));
    }

    @Bean
    @StepScope
    ItemProcessor<AccountActivity, BankStatement> statementProcessor(@Value("#{jobParameters['period']}") String period) {
        YearMonth month = YearMonth.parse(period);
        return activity -> StatementCalculator.build(activity.account(), activity.operations(), month);
    }

    @Bean
    ItemWriter<BankStatement> statementWriter(BankStatementRepository repository) {
        return chunk -> chunk.getItems().forEach(statement -> repository
                .findByAccountIdAndPeriod(statement.getAccountId(), statement.getPeriod())
                .ifPresentOrElse(existing -> {
                    existing.replaceWith(statement);
                    repository.save(existing);
                }, () -> repository.save(statement)));
    }
}
