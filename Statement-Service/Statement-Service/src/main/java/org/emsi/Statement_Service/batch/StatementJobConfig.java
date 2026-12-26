package org.emsi.Statement_Service.batch;

import java.time.YearMonth;

import org.emsi.Statement_Service.clients.EBankRestClient;
import org.emsi.Statement_Service.entities.BankStatement;
import org.emsi.Statement_Service.model.BankAccount;
import org.emsi.Statement_Service.repository.BankStatementRepository;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.support.ListItemReader;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class StatementJobConfig {

    public static final String JOB_NAME = "monthlyStatementJob";

    @Bean
    Job monthlyStatementJob(JobRepository jobRepository, Step statementStep) {
        return new JobBuilder(JOB_NAME, jobRepository).start(statementStep).build();
    }

    @Bean
    Step statementStep(JobRepository jobRepository, PlatformTransactionManager transactionManager,
                       ListItemReader<BankAccount> accountReader,
                       ItemProcessor<BankAccount, BankStatement> statementProcessor,
                       ItemWriter<BankStatement> statementWriter,
                       @Value("${statements.chunk-size:10}") int chunkSize) {
        return new StepBuilder("statementStep", jobRepository)
                .<BankAccount, BankStatement>chunk(chunkSize)
                .transactionManager(transactionManager)
                .reader(accountReader)
                .processor(statementProcessor)
                .writer(statementWriter)
                .build();
    }

    @Bean
    @StepScope
    ListItemReader<BankAccount> accountReader(EBankRestClient ebank) {
        return new ListItemReader<>(ebank.findAllAccounts());
    }

    @Bean
    @StepScope
    ItemProcessor<BankAccount, BankStatement> statementProcessor(EBankRestClient ebank,
                                                                 @Value("#{jobParameters['period']}") String period) {
        YearMonth month = YearMonth.parse(period);
        return account -> StatementCalculator.build(account, ebank.findOperations(account.id()), month);
    }

    @Bean
    ItemWriter<BankStatement> statementWriter(BankStatementRepository repository) {
        return chunk -> chunk.getItems().forEach(statement -> {
            repository.findByAccountIdAndPeriod(statement.getAccountId(), statement.getPeriod())
                    .ifPresent(existing -> {
                        repository.delete(existing);
                        repository.flush();
                    });
            repository.save(statement);
        });
    }
}
