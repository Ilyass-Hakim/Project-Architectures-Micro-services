package org.emsi.Statement_Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import org.emsi.Statement_Service.clients.EBankRestClient;
import org.emsi.Statement_Service.dto.GenerationResultDTO;
import org.emsi.Statement_Service.entities.BankStatement;
import org.emsi.Statement_Service.model.BankAccount;
import org.emsi.Statement_Service.model.Operation;
import org.emsi.Statement_Service.repository.BankStatementRepository;
import org.emsi.Statement_Service.service.StatementJobService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"DISCOVERY_ENABLED=false", "spring.datasource.url=jdbc:h2:mem:statement-test"})
@AutoConfigureMockMvc
class StatementServiceApplicationTests {

	private static final YearMonth DECEMBER = YearMonth.of(2026, 12);

	@Autowired
	private StatementJobService jobService;

	@Autowired
	private BankStatementRepository repository;

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private EBankRestClient ebank;

	@BeforeEach
	void setUp() {
		repository.deleteAll();
		when(ebank.findAllAccounts()).thenReturn(List.of(
				new BankAccount("acc-1", 1300.0, "MAD", 2L),
				new BankAccount("acc-2", 300.0, "MAD", 3L)));
		when(ebank.findOperations("acc-1")).thenReturn(List.of(
				new Operation(1L, "acc-1", "CREDIT", 1000.0, 1000.0, "Ouverture", LocalDateTime.of(2026, 11, 20, 9, 0)),
				new Operation(2L, "acc-1", "CREDIT", 500.0, 1500.0, "Salaire", LocalDateTime.of(2026, 12, 1, 8, 0)),
				new Operation(3L, "acc-1", "DEBIT", 200.0, 1300.0, "Courses", LocalDateTime.of(2026, 12, 15, 18, 30))));
		when(ebank.findOperations("acc-2")).thenReturn(List.of());
	}

	@Test
	void batchJobWritesOneStatementPerAccountForTheMonth() {
		GenerationResultDTO result = jobService.generate(DECEMBER);

		assertThat(result.status()).isEqualTo("COMPLETED");
		assertThat(result.statements()).isEqualTo(2);

		BankStatement first = repository.findByAccountIdAndPeriod("acc-1", "2026-12").orElseThrow();
		assertThat(first.getCustomerId()).isEqualTo(2L);
		assertThat(first.getOpeningBalance()).isEqualTo(1000.0);
		assertThat(first.getClosingBalance()).isEqualTo(1300.0);
		assertThat(first.getTotalCredit()).isEqualTo(500.0);
		assertThat(first.getTotalDebit()).isEqualTo(200.0);
		assertThat(first.getOperationsCount()).isEqualTo(2);
		assertThat(first.getLines()).extracting("description").containsExactly("Salaire", "Courses");

		BankStatement quiet = repository.findByAccountIdAndPeriod("acc-2", "2026-12").orElseThrow();
		assertThat(quiet.getOpeningBalance()).isEqualTo(300.0);
		assertThat(quiet.getClosingBalance()).isEqualTo(300.0);
		assertThat(quiet.getOperationsCount()).isZero();
	}

	@Test
	void runningTheJobAgainReplacesTheStatementsOfTheMonth() {
		jobService.generate(DECEMBER);
		jobService.generate(DECEMBER);

		assertThat(repository.findByPeriodOrderByAccountId("2026-12")).hasSize(2);
	}

	@Test
	void restApiTriggersTheJobAndServesStatements() throws Exception {
		mockMvc.perform(post("/api/statements/generate").param("period", "2026-12"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("COMPLETED"))
				.andExpect(jsonPath("$.statements").value(2));

		mockMvc.perform(get("/api/statements").param("period", "2026-12"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)));
		mockMvc.perform(get("/api/statements/customer/{customerId}", 2))
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].lines", hasSize(2)));
		mockMvc.perform(get("/api/statements/{id}", 9999))
				.andExpect(status().isNotFound());
	}
}
