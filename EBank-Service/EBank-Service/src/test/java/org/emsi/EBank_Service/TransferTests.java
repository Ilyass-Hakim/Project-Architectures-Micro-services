package org.emsi.EBank_Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.emsi.EBank_Service.clients.CustomerRestClient;
import org.emsi.EBank_Service.entities.BankAccount;
import org.emsi.EBank_Service.enums.AccountType;
import org.emsi.EBank_Service.model.Customer;
import org.emsi.EBank_Service.repository.AccountOperationRepository;
import org.emsi.EBank_Service.repository.BankAccountRepository;
import org.emsi.EBank_Service.transfers.TransferRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import feign.FeignException;
import feign.Request;

@SpringBootTest(properties = {"DISCOVERY_ENABLED=false", "spring.datasource.url=jdbc:h2:mem:ebank-transfers-test",
		"ebank.seed-data=false", "ebank.transfers.max-amount=800", "ebank.transfers.daily-limit=1000"})
@AutoConfigureMockMvc
class TransferTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private BankAccountRepository accounts;

	@Autowired
	private AccountOperationRepository operations;

	@Autowired
	private TransferRepository transfers;

	@MockitoBean
	private CustomerRestClient customerRestClient;

	@MockitoBean
	private KafkaTemplate<String, String> kafkaTemplate;

	private String imaneCurrent;
	private String imaneSaving;
	private String mohamedCurrent;
	private String mohamedEuro;

	@BeforeEach
	void setUp() {
		reset(kafkaTemplate);
		transfers.deleteAll();
		operations.deleteAll();
		accounts.deleteAll();
		when(kafkaTemplate.send(anyString(), anyString(), anyString())).thenReturn(new CompletableFuture<>());
		when(customerRestClient.findCustomerById(anyLong()))
				.thenAnswer(call -> new Customer(call.getArgument(0), "Client", "client@gmail.com"));
		Request request = Request.create(Request.HttpMethod.GET, "/api/customers/by-email", Map.of(), null,
				StandardCharsets.UTF_8, null);
		when(customerRestClient.findCustomerByEmail(anyString()))
				.thenThrow(new FeignException.NotFound("Not Found", request, null, null));
		doReturn(new Customer(2L, "Imane", "imane@gmail.com")).when(customerRestClient).findCustomerByEmail("imane@gmail.com");
		doReturn(new Customer(1L, "Mohamed", "mohamed@gmail.com")).when(customerRestClient).findCustomerByEmail("mohamed@gmail.com");
		imaneCurrent = account(2L, 1000.0, "MAD", AccountType.CURRENT_ACCOUNT);
		imaneSaving = account(2L, 0.0, "MAD", AccountType.SAVING_ACCOUNT);
		mohamedCurrent = account(1L, 500.0, "MAD", AccountType.CURRENT_ACCOUNT);
		mohamedEuro = account(1L, 100.0, "EUR", AccountType.CURRENT_ACCOUNT);
	}

	@Test
	void transferDebitsAndCreditsAtomicallyAndPublishesBothOperations() throws Exception {
		mockMvc.perform(transfer(imaneCurrent, mohamedCurrent, "300", "Loyer", key()).with(client("imane@gmail.com")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.reference", startsWith("VIR-")))
				.andExpect(jsonPath("$.amount").value(300))
				.andExpect(jsonPath("$.currency").value("MAD"));

		assertThat(balance(imaneCurrent)).isEqualTo(700.0);
		assertThat(balance(mohamedCurrent)).isEqualTo(800.0);
		assertThat(operations.findByAccountIdOrderByOperationDateDesc(imaneCurrent).getFirst().getDescription())
				.startsWith("Virement vers").endsWith("Loyer");
		assertThat(operations.findByAccountIdOrderByOperationDateDesc(mohamedCurrent).getFirst().getDescription())
				.startsWith("Virement de");
		verify(kafkaTemplate, times(1)).send(eq("bank-operations"), eq(imaneCurrent), anyString());
		verify(kafkaTemplate, times(1)).send(eq("bank-operations"), eq(mohamedCurrent), anyString());
	}

	@Test
	void replayingTheSameRequestDoesNotDebitTwice() throws Exception {
		String key = key();
		mockMvc.perform(transfer(imaneCurrent, imaneSaving, "200", null, key).with(client("imane@gmail.com")))
				.andExpect(status().isCreated());
		mockMvc.perform(transfer(imaneCurrent, imaneSaving, "200", null, key).with(client("imane@gmail.com")))
				.andExpect(status().isOk());

		assertThat(balance(imaneCurrent)).isEqualTo(800.0);
		assertThat(balance(imaneSaving)).isEqualTo(200.0);
		assertThat(transfers.count()).isEqualTo(1);

		mockMvc.perform(transfer(imaneCurrent, imaneSaving, "250", null, key).with(client("imane@gmail.com")))
				.andExpect(status().isConflict());
	}

	@Test
	void aClientCannotDebitSomeoneElsesAccount() throws Exception {
		mockMvc.perform(transfer(mohamedCurrent, imaneCurrent, "100", null, key()).with(client("imane@gmail.com")))
				.andExpect(status().isForbidden());

		assertThat(balance(mohamedCurrent)).isEqualTo(500.0);
		assertThat(balance(imaneCurrent)).isEqualTo(1000.0);
		verify(kafkaTemplate, never()).send(anyString(), anyString(), anyString());
	}

	@Test
	void invalidTransfersAreRejectedWithoutMovingMoney() throws Exception {
		mockMvc.perform(transfer(imaneCurrent, imaneCurrent, "10", null, key()).with(client("imane@gmail.com")))
				.andExpect(status().isBadRequest());
		mockMvc.perform(transfer(imaneCurrent, mohamedEuro, "10", null, key()).with(client("imane@gmail.com")))
				.andExpect(status().isBadRequest());
		mockMvc.perform(transfer(imaneCurrent, mohamedCurrent, "10.555", null, key()).with(client("imane@gmail.com")))
				.andExpect(status().isBadRequest());
		mockMvc.perform(transfer(imaneCurrent, mohamedCurrent, "-5", null, key()).with(client("imane@gmail.com")))
				.andExpect(status().isBadRequest());
		mockMvc.perform(transfer(imaneCurrent, mohamedCurrent, "900", null, key()).with(client("imane@gmail.com")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail", startsWith("Le montant dépasse le plafond")));
		mockMvc.perform(transfer(imaneSaving, mohamedCurrent, "50", null, key()).with(client("imane@gmail.com")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("Solde insuffisant sur le compte à débiter."));
		mockMvc.perform(transfer(imaneCurrent, "unknown-account", "10", null, key()).with(client("imane@gmail.com")))
				.andExpect(status().isNotFound());

		assertThat(balance(imaneCurrent)).isEqualTo(1000.0);
		assertThat(transfers.count()).isZero();
		verify(kafkaTemplate, never()).send(anyString(), anyString(), anyString());
	}

	@Test
	void theDailyLimitCoversAllTransfersOfTheDay() throws Exception {
		accounts.findById(imaneCurrent).ifPresent(account -> {
			account.setBalance(5000.0);
			accounts.save(account);
		});
		mockMvc.perform(transfer(imaneCurrent, mohamedCurrent, "700", null, key()).with(client("imane@gmail.com")))
				.andExpect(status().isCreated());
		mockMvc.perform(transfer(imaneCurrent, mohamedCurrent, "400", null, key()).with(client("imane@gmail.com")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail", startsWith("Ce virement dépasse votre plafond journalier")));

		mockMvc.perform(get("/api/transfers/limits").with(client("imane@gmail.com")))
				.andExpect(jsonPath("$.maxAmount").value(800))
				.andExpect(jsonPath("$.dailyLimit").value(1000))
				.andExpect(jsonPath("$.sentToday").value(700));
	}

	@Test
	void accessIsCheckedOnTheServer() throws Exception {
		mockMvc.perform(transfer(imaneCurrent, mohamedCurrent, "10", null, key()))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(transfer(imaneCurrent, mohamedCurrent, "10", null, key()).with(advisor()))
				.andExpect(status().isForbidden());
		mockMvc.perform(transfer(imaneCurrent, mohamedCurrent, "10", null, null).with(client("imane@gmail.com")))
				.andExpect(status().isBadRequest());
		mockMvc.perform(transfer(imaneCurrent, mohamedCurrent, "10", null, "short").with(client("imane@gmail.com")))
				.andExpect(status().isBadRequest());
		mockMvc.perform(transfer(imaneCurrent, mohamedCurrent, "10", null, key()).with(client("ghost@gmail.com")))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/transfers").with(client("imane@gmail.com")))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/transfers"))
				.andExpect(status().isNotFound());
		assertThat(balance(imaneCurrent)).isEqualTo(1000.0);
	}

	@Test
	void eachCustomerSeesTheTransfersOfItsOwnAccounts() throws Exception {
		mockMvc.perform(transfer(imaneCurrent, mohamedCurrent, "100", null, key()).with(client("imane@gmail.com")))
				.andExpect(status().isCreated());
		mockMvc.perform(transfer(imaneCurrent, imaneSaving, "50", null, key()).with(client("imane@gmail.com")))
				.andExpect(status().isCreated());

		mockMvc.perform(get("/api/transfers/me").with(client("imane@gmail.com")))
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].direction").value("INTERNAL"))
				.andExpect(jsonPath("$[1].direction").value("SENT"));
		mockMvc.perform(get("/api/transfers/me").with(client("mohamed@gmail.com")))
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].direction").value("RECEIVED"));
		mockMvc.perform(get("/api/transfers").with(advisor()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)));
	}

	private String account(Long customerId, double balance, String currency, AccountType type) {
		return accounts.save(BankAccount.builder().customerId(customerId).balance(balance).currency(currency).type(type).build()).getId();
	}

	private double balance(String accountId) {
		return accounts.findById(accountId).orElseThrow().getBalance();
	}

	private static MockHttpServletRequestBuilder transfer(String source, String destination, String amount, String description, String key) {
		String label = description == null ? "null" : "\"" + description + "\"";
		MockHttpServletRequestBuilder request = post("/api/transfers").contentType(MediaType.APPLICATION_JSON)
				.content("{\"sourceAccountId\":\"%s\",\"destinationAccountId\":\"%s\",\"amount\":%s,\"description\":%s}"
						.formatted(source, destination, amount, label));
		return key == null ? request : request.header("Idempotency-Key", key);
	}

	private static String key() {
		return UUID.randomUUID().toString();
	}

	private static JwtRequestPostProcessor client(String email) {
		return jwt().jwt(token -> token.claim("email", email).claim("preferred_username", email))
				.authorities(new SimpleGrantedAuthority("ROLE_CLIENT"));
	}

	private static JwtRequestPostProcessor advisor() {
		return jwt().jwt(token -> token.claim("preferred_username", "conseiller"))
				.authorities(new SimpleGrantedAuthority("ROLE_ADVISOR"));
	}
}
