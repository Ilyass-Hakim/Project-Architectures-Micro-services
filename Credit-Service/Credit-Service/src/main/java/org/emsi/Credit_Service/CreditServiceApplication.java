package org.emsi.Credit_Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.emsi.Credit_Service.entities.CreditRequest;
import org.emsi.Credit_Service.enums.Channel;
import org.emsi.Credit_Service.enums.CreditStatus;
import org.emsi.Credit_Service.repository.CreditRequestRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;

@SpringBootApplication
@OpenAPIDefinition(info = @Info(title = "Credit-Service API", version = "1.0",
		description = "Gestion des demandes de crédit"))
@EnableFeignClients
public class CreditServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(CreditServiceApplication.class, args);
	}

	@Bean
	@ConditionalOnProperty(name = "credit.seed-data", havingValue = "true", matchIfMissing = true)
	CommandLineRunner seedCreditRequests(CreditRequestRepository repository) {
		return args -> {
			if (repository.count() > 0) return;
			LocalDateTime now = LocalDateTime.now();
			repository.saveAll(List.of(
					CreditRequest.builder().reference("CR-DEMO-0001").customerId(1L)
							.amount(new BigDecimal("50000")).durationMonths(24).channel(Channel.WEB)
							.status(CreditStatus.PENDING).submittedAt(now.minusDays(1)).build(),
					CreditRequest.builder().reference("CR-DEMO-0002").customerId(2L)
							.amount(new BigDecimal("120000")).durationMonths(60).channel(Channel.WEB)
							.status(CreditStatus.ACCEPTED).decisionReason("Dossier complet")
							.submittedAt(now.minusDays(5)).decidedAt(now.minusDays(3)).build(),
					CreditRequest.builder().reference("CR-DEMO-0003").customerId(3L)
							.amount(new BigDecimal("300000")).durationMonths(120).channel(Channel.TELEGRAM)
							.status(CreditStatus.REJECTED).decisionReason("Taux d'endettement trop élevé")
							.submittedAt(now.minusDays(4)).decidedAt(now.minusDays(2)).build()
			));
		};
	}

}
