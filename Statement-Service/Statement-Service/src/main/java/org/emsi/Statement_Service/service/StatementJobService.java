package org.emsi.Statement_Service.service;

import java.time.YearMonth;
import java.util.UUID;

import org.emsi.Statement_Service.dto.GenerationResultDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class StatementJobService {

    private static final Logger log = LoggerFactory.getLogger(StatementJobService.class);

    private final JobOperator jobOperator;
    private final Job monthlyStatementJob;

    public StatementJobService(JobOperator jobOperator, Job monthlyStatementJob) {
        this.jobOperator = jobOperator;
        this.monthlyStatementJob = monthlyStatementJob;
    }

    public GenerationResultDTO generate(YearMonth period) {
        JobParameters parameters = new JobParametersBuilder()
                .addString("period", period.toString())
                .addString("run.id", UUID.randomUUID().toString())
                .toJobParameters();
        try {
            JobExecution execution = jobOperator.start(monthlyStatementJob, parameters);
            long written = execution.getStepExecutions().stream().mapToLong(StepExecution::getWriteCount).sum();
            return new GenerationResultDTO(period.toString(), execution.getStatus().name(), written);
        } catch (Exception e) {
            throw new StatementGenerationException(period, e);
        }
    }

    @Scheduled(cron = "${statements.cron:0 0 2 1 * *}")
    public void generatePreviousMonth() {
        GenerationResultDTO result = generate(YearMonth.now().minusMonths(1));
        log.info("Monthly statements {}: {} ({} statements)", result.period(), result.status(), result.statements());
    }
}
