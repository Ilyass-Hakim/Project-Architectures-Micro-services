package org.emsi.EBank_Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.CompletableFuture;

import org.emsi.EBank_Service.clients.CustomerRestClient;
import org.emsi.EBank_Service.entities.BankAccount;
import org.emsi.EBank_Service.enums.AccountType;
import org.emsi.EBank_Service.model.Customer;
import org.emsi.EBank_Service.repository.BankAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"DISCOVERY_ENABLED=false", "spring.datasource.url=jdbc:h2:mem:ebank-operations-test"})
@AutoConfigureMockMvc
class AccountOperationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private BankAccountRepository bankAccountRepository;

	@MockitoBean
	private CustomerRestClient customerRestClient;

	@MockitoBean
	private KafkaTemplate<String, String> kafkaTemplate;

	private String accountId;

	@BeforeEach
	void setUp() {
		reset(kafkaTemplate);
		when(customerRestClient.findCustomerById(anyLong()))
				.thenAnswer(call -> new Customer(call.getArgument(0), "Imane", "imane@gmail.com"));
		when(kafkaTemplate.send(anyString(), anyString(), anyString())).thenReturn(new CompletableFuture<>());
		accountId = bankAccountRepository.save(BankAccount.builder()
				.balance(1000.0).currency("MAD").type(AccountType.CURRENT_ACCOUNT).customerId(2L).build()).getId();
	}

	@Test
	void creditAndDebitUpdateBalanceAndPublishEvents() throws Exception {
		mockMvc.perform(post("/api/bankAccounts/{id}/operations", accountId).contentType(MediaType.APPLICATION_JSON).with(advisor())
						.content("{\"type\":\"CREDIT\",\"amount\":500,\"description\":\"Salaire\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.type").value("CREDIT"))
				.andExpect(jsonPath("$.balanceAfter").value(1500.0));

		mockMvc.perform(post("/api/bankAccounts/{id}/operations", accountId).contentType(MediaType.APPLICATION_JSON).with(advisor())
						.content("{\"type\":\"DEBIT\",\"amount\":200}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.balanceAfter").value(1300.0));

		mockMvc.perform(get("/api/bankAccounts/{id}/operations", accountId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)));

		mockMvc.perform(get("/api/bankAccounts/{id}", accountId))
				.andExpect(jsonPath("$.balance").value(1300.0));

		ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
		verify(kafkaTemplate, org.mockito.Mockito.times(2)).send(eq("bank-operations"), eq(accountId), payload.capture());
		assertThat(payload.getAllValues().get(0))
				.contains("\"accountId\":\"" + accountId + "\"", "\"customerId\":2", "\"type\":\"CREDIT\"",
						"\"amount\":500.0", "\"currency\":\"MAD\"", "\"balanceAfter\":1500.0", "\"operationDate\"");
		assertThat(payload.getAllValues().get(1)).contains("\"type\":\"DEBIT\"", "\"balanceAfter\":1300.0");
	}

	@Test
	void rejectsDebitAboveBalanceWithoutPublishing() throws Exception {
		mockMvc.perform(post("/api/bankAccounts/{id}/operations", accountId).contentType(MediaType.APPLICATION_JSON).with(advisor())
						.content("{\"type\":\"DEBIT\",\"amount\":5000}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("Insufficient balance on account " + accountId));

		mockMvc.perform(get("/api/bankAccounts/{id}", accountId))
				.andExpect(jsonPath("$.balance").value(1000.0));
		verify(kafkaTemplate, never()).send(anyString(), anyString(), anyString());
	}

	@Test
	void rejectsInvalidOperations() throws Exception {
		mockMvc.perform(post("/api/bankAccounts/{id}/operations", accountId).contentType(MediaType.APPLICATION_JSON).with(advisor())
						.content("{\"type\":\"CREDIT\",\"amount\":-10}"))
				.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/bankAccounts/{id}/operations", "unknown").contentType(MediaType.APPLICATION_JSON).with(advisor())
						.content("{\"type\":\"CREDIT\",\"amount\":10}"))
				.andExpect(status().isNotFound());

		mockMvc.perform(get("/accountOperations"))
				.andExpect(status().isNotFound());
	}

	@Test
	void onlyAdvisorsCanRecordOperations() throws Exception {
		mockMvc.perform(post("/api/bankAccounts/{id}/operations", accountId).contentType(MediaType.APPLICATION_JSON)
						.content("{\"type\":\"CREDIT\",\"amount\":10}"))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/bankAccounts/{id}/operations", accountId).contentType(MediaType.APPLICATION_JSON)
						.content("{\"type\":\"CREDIT\",\"amount\":10}").with(client()))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/bankAccounts/{id}", accountId))
				.andExpect(jsonPath("$.balance").value(1000.0));
	}

	private static JwtRequestPostProcessor advisor() {
		return jwt().jwt(token -> token.claim("preferred_username", "conseiller"))
				.authorities(new SimpleGrantedAuthority("ROLE_ADVISOR"));
	}

	private static JwtRequestPostProcessor client() {
		return jwt().jwt(token -> token.claim("email", "imane@gmail.com"))
				.authorities(new SimpleGrantedAuthority("ROLE_CLIENT"));
	}
}
