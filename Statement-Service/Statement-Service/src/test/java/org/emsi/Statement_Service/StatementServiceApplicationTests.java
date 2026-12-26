package org.emsi.Statement_Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import org.emsi.Statement_Service.clients.CustomerRestClient;
import org.emsi.Statement_Service.clients.EBankRestClient;
import org.emsi.Statement_Service.dto.GenerationResultDTO;
import org.emsi.Statement_Service.entities.BankStatement;
import org.emsi.Statement_Service.model.BankAccount;
import org.emsi.Statement_Service.model.Customer;
import org.emsi.Statement_Service.model.Operation;
import org.emsi.Statement_Service.repository.BankStatementRepository;
import org.emsi.Statement_Service.service.StatementJobService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import feign.FeignException;
import feign.Request;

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

	@MockitoBean
	private CustomerRestClient customers;

	@BeforeEach
	void setUp() {
		repository.deleteAll();
		when(ebank.findAllAccounts()).thenReturn(List.of(
				new BankAccount("acc-1", 1300.0, "MAD", 2L),
				new BankAccount("acc-2", 300.0, "MAD", 3L),
				new BankAccount("acc-3", 50.0, "MAD", 2L),
				new BankAccount("acc-4", 700.0, "MAD", 1L)));
		when(ebank.findOperations("acc-1")).thenReturn(List.of(
				new Operation(1L, "acc-1", "CREDIT", 1000.0, 1000.0, "Ouverture", LocalDateTime.of(2026, 11, 20, 9, 0)),
				new Operation(2L, "acc-1", "CREDIT", 500.0, 1500.0, "Salaire", LocalDateTime.of(2026, 12, 1, 8, 0)),
				new Operation(3L, "acc-1", "DEBIT", 200.0, 1300.0, "Courses", LocalDateTime.of(2026, 12, 15, 18, 30))));
		when(ebank.findOperations("acc-2")).thenReturn(List.of(
				new Operation(4L, "acc-2", "CREDIT", 100.0, 300.0, "Versement", LocalDateTime.of(2026, 12, 5, 10, 0))));
		when(ebank.findOperations("acc-3")).thenReturn(List.of(
				new Operation(5L, "acc-3", "CREDIT", 50.0, 50.0, "Ouverture", LocalDateTime.of(2026, 10, 2, 11, 0))));
		when(ebank.findOperations("acc-4")).thenReturn(List.of());
		Request request = Request.create(Request.HttpMethod.GET, "/api/customers/by-email", Map.of(), null,
				StandardCharsets.UTF_8, null);
		when(customers.findCustomerByEmail(anyString()))
				.thenThrow(new FeignException.NotFound("Not Found", request, null, null));
		doReturn(new Customer(2L, "Imane", "imane@gmail.com")).when(customers).findCustomerByEmail("imane@gmail.com");
		doReturn(new Customer(1L, "Mohamed", "mohamed@gmail.com")).when(customers).findCustomerByEmail("mohamed@gmail.com");
	}

	@Test
	void batchJobWritesOneStatementPerActiveAccountForTheMonth() {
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

		BankStatement second = repository.findByAccountIdAndPeriod("acc-2", "2026-12").orElseThrow();
		assertThat(second.getOpeningBalance()).isEqualTo(200.0);
		assertThat(second.getClosingBalance()).isEqualTo(300.0);
		assertThat(second.getOperationsCount()).isEqualTo(1);

		assertThat(repository.findByAccountIdAndPeriod("acc-3", "2026-12")).isEmpty();
		assertThat(repository.findByAccountIdAndPeriod("acc-4", "2026-12")).isEmpty();
	}

	@Test
	void statementsNoLongerBackedByOperationsAreRemovedWhenTheJobRuns() {
		LocalDateTime earlier = LocalDateTime.now().minusDays(1);
		repository.save(BankStatement.builder().accountId("acc-4").customerId(1L).period("2026-12").currency("MAD")
				.openingBalance(700.0).closingBalance(700.0).generatedAt(earlier).build());
		repository.save(BankStatement.builder().accountId("closed-account").customerId(3L).period("2026-12").currency("MAD")
				.operationsCount(3).generatedAt(earlier).build());
		repository.save(BankStatement.builder().accountId("acc-4").customerId(1L).period("2026-11").currency("MAD")
				.operationsCount(1).generatedAt(earlier).build());

		jobService.generate(DECEMBER);

		assertThat(repository.findByPeriodOrderByAccountId("2026-12")).extracting("accountId").containsExactly("acc-1", "acc-2");
		assertThat(repository.findByAccountIdAndPeriod("acc-4", "2026-11")).isPresent();
	}

	@Test
	void runningTheJobAgainForTheSameMonthCreatesNoDuplicate() {
		jobService.generate(DECEMBER);
		Long firstId = repository.findByAccountIdAndPeriod("acc-1", "2026-12").orElseThrow().getId();

		GenerationResultDTO second = jobService.generate(DECEMBER);

		assertThat(second.statements()).isEqualTo(2);
		assertThat(repository.findByPeriodOrderByAccountId("2026-12")).hasSize(2);
		BankStatement again = repository.findByAccountIdAndPeriod("acc-1", "2026-12").orElseThrow();
		assertThat(again.getId()).isEqualTo(firstId);
		assertThat(again.getLines()).hasSize(2);
	}

	@Test
	void advisorTriggersTheJobAndReadsAllStatements() throws Exception {
		mockMvc.perform(post("/api/statements/generate").param("period", "2026-12").with(advisor()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("COMPLETED"))
				.andExpect(jsonPath("$.statements").value(2));

		mockMvc.perform(get("/api/statements").param("period", "2026-12").with(advisor()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)));
		mockMvc.perform(get("/api/statements/customer/{customerId}", 2).with(advisor()))
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].lines", hasSize(2)));
		mockMvc.perform(get("/api/statements/{id}", 9999).with(advisor()))
				.andExpect(status().isNotFound());
	}

	@Test
	void clientSeesOnlyItsOwnStatements() throws Exception {
		jobService.generate(DECEMBER);
		Long imaneStatement = repository.findByAccountIdAndPeriod("acc-1", "2026-12").orElseThrow().getId();
		Long otherStatement = repository.findByAccountIdAndPeriod("acc-2", "2026-12").orElseThrow().getId();

		mockMvc.perform(get("/api/statements/me").with(client("imane@gmail.com")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].accountId").value("acc-1"))
				.andExpect(jsonPath("$[0].closingBalance").value(1300.0));
		mockMvc.perform(get("/api/statements/me").param("period", "2026-11").with(client("imane@gmail.com")))
				.andExpect(jsonPath("$", hasSize(0)));
		mockMvc.perform(get("/api/statements/{id}", imaneStatement).with(client("imane@gmail.com")))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/statements/{id}", otherStatement).with(client("imane@gmail.com")))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/statements/me").with(client("ghost@gmail.com")))
				.andExpect(status().isForbidden());
	}

	@Test
	void clientDownloadsOnlyItsOwnStatementsAsPdf() throws Exception {
		jobService.generate(DECEMBER);
		Long imaneStatement = repository.findByAccountIdAndPeriod("acc-1", "2026-12").orElseThrow().getId();
		Long otherStatement = repository.findByAccountIdAndPeriod("acc-2", "2026-12").orElseThrow().getId();
		when(customers.findCustomerById(2L)).thenReturn(new Customer(2L, "Imane", "imane@gmail.com"));

		MvcResult result = mockMvc.perform(get("/api/statements/{id}/pdf", imaneStatement).with(client("imane@gmail.com")))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Type", "application/pdf"))
				.andExpect(header().string("Content-Disposition", containsString("releve-2026-12-acc1.pdf")))
				.andReturn();
		byte[] pdf = result.getResponse().getContentAsByteArray();
		assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
		assertThat(pdf.length).isGreaterThan(1000);

		mockMvc.perform(get("/api/statements/{id}/pdf", otherStatement).with(client("imane@gmail.com")))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/statements/{id}/pdf", imaneStatement))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/statements/{id}/pdf", otherStatement).with(advisor()))
				.andExpect(status().isOk());
	}

	@Test
	void rolesAreCheckedOnTheServer() throws Exception {
		mockMvc.perform(get("/api/statements/me"))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/statements/generate").with(client("imane@gmail.com")))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/statements").with(client("imane@gmail.com")))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/statements/me").with(advisor()))
				.andExpect(status().isForbidden());
	}

	@Test
	void aiAgentReadsTheStatementsOfALinkedCustomer() throws Exception {
		jobService.generate(DECEMBER);

		mockMvc.perform(get("/api/statements/customer/{customerId}", 2).param("period", "2026-12").with(agent()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].totalCredit").value(500.0));
		mockMvc.perform(get("/api/statements/customer/{customerId}", 2).param("period", "2026-11").with(agent()))
				.andExpect(jsonPath("$", hasSize(0)));
		mockMvc.perform(get("/api/statements").with(agent()))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/statements/generate").with(agent()))
				.andExpect(status().isForbidden());
	}

	private static JwtRequestPostProcessor agent() {
		return jwt().jwt(token -> token.claim("preferred_username", "service-account-ebank-agent"))
				.authorities(new SimpleGrantedAuthority("ROLE_AGENT"));
	}

	private static JwtRequestPostProcessor client(String email) {
		return jwt().jwt(token -> token.claim("email", email).claim("preferred_username", email))
				.authorities(new SimpleGrantedAuthority("ROLE_CLIENT"));
	}

	private static JwtRequestPostProcessor advisor() {
		return jwt().jwt(token -> token.claim("email", "conseiller@ebank.ma").claim("preferred_username", "conseiller"))
				.authorities(new SimpleGrantedAuthority("ROLE_ADVISOR"));
	}
}
