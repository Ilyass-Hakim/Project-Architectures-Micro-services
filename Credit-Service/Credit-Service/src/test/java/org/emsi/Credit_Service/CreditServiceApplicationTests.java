package org.emsi.Credit_Service;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

import org.emsi.Credit_Service.clients.CustomerRestClient;
import org.emsi.Credit_Service.model.Customer;
import org.emsi.Credit_Service.repository.CreditRequestRepository;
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

import com.jayway.jsonpath.JsonPath;

import feign.FeignException;
import feign.Request;

@SpringBootTest(properties = {"DISCOVERY_ENABLED=false", "credit.seed-data=false",
		"spring.datasource.url=jdbc:h2:mem:credit-test"})
@AutoConfigureMockMvc
class CreditServiceApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private CreditRequestRepository repository;

	@MockitoBean
	private CustomerRestClient customerRestClient;

	@MockitoBean
	private KafkaTemplate<String, String> kafkaTemplate;

	@BeforeEach
	void setUp() {
		repository.deleteAll();
		when(customerRestClient.findCustomerById(anyLong()))
				.thenAnswer(call -> new Customer(call.getArgument(0), "Customer", "customer@gmail.com"));
		Request request = Request.create(Request.HttpMethod.GET, "/api/customers/by-email", Map.of(), null,
				StandardCharsets.UTF_8, null);
		when(customerRestClient.findCustomerByEmail(anyString()))
				.thenThrow(new FeignException.NotFound("Not Found", request, null, null));
		doReturn(new Customer(1L, "Mohamed", "mohamed@gmail.com"))
				.when(customerRestClient).findCustomerByEmail("mohamed@gmail.com");
		doReturn(new Customer(2L, "Imane", "imane@gmail.com"))
				.when(customerRestClient).findCustomerByEmail("imane@gmail.com");
	}

	@Test
	void exposesOpenApiDocumentationWithoutToken() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.info.title").value("Credit-Service API"))
				.andExpect(jsonPath("$.paths['/api/credits']").exists());
	}

	@Test
	void rejectsRequestsWithoutToken() throws Exception {
		mockMvc.perform(post("/api/credits").contentType(MediaType.APPLICATION_JSON)
						.content("{\"amount\":50000,\"durationMonths\":24}"))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/credits/stats"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void clientSubmitsRequestForTheIdentityOfItsToken() throws Exception {
		mockMvc.perform(post("/api/credits").with(client("imane@gmail.com")).contentType(MediaType.APPLICATION_JSON)
						.content("{\"customerId\":1,\"amount\":50000,\"durationMonths\":24}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.reference", matchesPattern("CR-\\d{8}-[A-Z0-9]{6}")))
				.andExpect(jsonPath("$.customerId").value(2))
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.channel").value("WEB"));
	}

	@Test
	void rejectsInvalidRequestsAndUnlinkedAccounts() throws Exception {
		mockMvc.perform(post("/api/credits").with(client("imane@gmail.com")).contentType(MediaType.APPLICATION_JSON)
						.content("{\"amount\":10,\"durationMonths\":500}"))
				.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/credits").with(client("ghost@gmail.com")).contentType(MediaType.APPLICATION_JSON)
						.content("{\"amount\":50000,\"durationMonths\":24}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void clientSeesOnlyItsOwnRequests() throws Exception {
		String imane = submit("imane@gmail.com", 30000, 24);
		submit("imane@gmail.com", 15000, 12);
		String mohamed = submit("mohamed@gmail.com", 80000, 60);

		mockMvc.perform(get("/api/credits/me").with(client("imane@gmail.com")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[*].customerId", everyItem(is(2))));

		mockMvc.perform(get("/api/credits/{reference}", imane).with(client("imane@gmail.com")))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/credits/{reference}", mohamed).with(client("imane@gmail.com")))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/credits/{reference}", mohamed).with(advisor()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.customerId").value(1));
	}

	@Test
	void clientCannotDecideOrReadDashboard() throws Exception {
		String reference = submit("imane@gmail.com", 30000, 24);

		mockMvc.perform(post("/api/credits/{reference}/decision", reference).with(client("imane@gmail.com"))
						.contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"ACCEPTED\"}"))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/credits/stats").with(client("imane@gmail.com")))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/credits").with(client("imane@gmail.com")))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/credits").with(advisor()).contentType(MediaType.APPLICATION_JSON)
						.content("{\"amount\":50000,\"durationMonths\":24}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void advisorDecisionIsFinalAndRejectionNeedsReason() throws Exception {
		String accepted = submit("mohamed@gmail.com", 80000, 36);
		String rejected = submit("imane@gmail.com", 20000, 12);

		decide(accepted, "{\"decision\":\"ACCEPTED\",\"reason\":\"Dossier complet\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ACCEPTED"))
				.andExpect(jsonPath("$.decidedAt").exists());
		decide(accepted, "{\"decision\":\"REJECTED\",\"reason\":\"Changement\"}")
				.andExpect(status().isConflict());

		decide(rejected, "{\"decision\":\"REJECTED\",\"reason\":\"  \"}")
				.andExpect(status().isBadRequest());
		decide(rejected, "{\"decision\":\"REJECTED\",\"reason\":\"Revenus insuffisants\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REJECTED"));

		mockMvc.perform(get("/api/credits/{reference}", rejected).with(client("imane@gmail.com")))
				.andExpect(jsonPath("$.status").value("REJECTED"))
				.andExpect(jsonPath("$.decisionReason").value("Revenus insuffisants"));
	}

	@Test
	void advisorReadsListsAndDashboardStats() throws Exception {
		submit("mohamed@gmail.com", 10000, 12);
		decide(submit("imane@gmail.com", 20000, 24), "{\"decision\":\"ACCEPTED\"}");
		decide(submit("imane@gmail.com", 30000, 36), "{\"decision\":\"REJECTED\",\"reason\":\"Test\"}");

		mockMvc.perform(get("/api/credits").param("status", "PENDING").with(advisor()))
				.andExpect(jsonPath("$", hasSize(1)));
		mockMvc.perform(get("/api/credits/customer/{customerId}", 2).with(advisor()))
				.andExpect(jsonPath("$", hasSize(2)));

		String today = LocalDate.now().toString();
		mockMvc.perform(get("/api/credits/stats").param("from", today).param("to", today).with(advisor()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.total").value(3))
				.andExpect(jsonPath("$.pending").value(1))
				.andExpect(jsonPath("$.accepted").value(1))
				.andExpect(jsonPath("$.rejected").value(1))
				.andExpect(jsonPath("$.averageDecisionDelaySeconds").value(0));
		mockMvc.perform(get("/api/credits/stats").param("from", LocalDate.now().plusDays(1).toString()).with(advisor()))
				.andExpect(jsonPath("$.total").value(0))
				.andExpect(jsonPath("$.averageDecisionDelaySeconds").doesNotExist());
	}

	@Test
	void submissionsAndDecisionsArePublishedForAnalytics() throws Exception {
		String reference = submit("imane@gmail.com", 30000, 24);
		verify(kafkaTemplate).send(eq("credit-events"), eq(reference), contains("\"status\":\"PENDING\""));

		decide(reference, "{\"decision\":\"ACCEPTED\",\"reason\":\"Dossier complet\"}");
		verify(kafkaTemplate).send(eq("credit-events"), eq(reference), contains("\"status\":\"ACCEPTED\""));
	}

	@Test
	void clientGeneratesLinkCodeAndSeesItsTelegramLinkStatus() throws Exception {
		mockMvc.perform(get("/api/credits/telegram/link").with(client("imane@gmail.com")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.linked").value(false));

		mockMvc.perform(post("/api/credits/telegram/link-code").with(client("imane@gmail.com")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.code", matchesPattern("[A-Z2-9]{6}")))
				.andExpect(jsonPath("$.expiresAt").exists());

		mockMvc.perform(post("/api/credits/telegram/link-code").with(advisor()))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/credits/telegram/link-code"))
				.andExpect(status().isUnauthorized());
	}

	private static JwtRequestPostProcessor client(String email) {
		return jwt().jwt(token -> token.claim("email", email).claim("preferred_username", email))
				.authorities(new SimpleGrantedAuthority("ROLE_CLIENT"));
	}

	private static JwtRequestPostProcessor advisor() {
		return jwt().jwt(token -> token.claim("email", "conseiller@ebank.ma").claim("preferred_username", "conseiller"))
				.authorities(new SimpleGrantedAuthority("ROLE_ADVISOR"));
	}

	private String submit(String email, int amount, int months) throws Exception {
		String body = mockMvc.perform(post("/api/credits").with(client(email)).contentType(MediaType.APPLICATION_JSON)
						.content("{\"amount\":%d,\"durationMonths\":%d}".formatted(amount, months)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.reference");
	}

	private org.springframework.test.web.servlet.ResultActions decide(String reference, String body) throws Exception {
		return mockMvc.perform(post("/api/credits/{reference}/decision", reference).with(advisor())
				.contentType(MediaType.APPLICATION_JSON).content(body));
	}
}
