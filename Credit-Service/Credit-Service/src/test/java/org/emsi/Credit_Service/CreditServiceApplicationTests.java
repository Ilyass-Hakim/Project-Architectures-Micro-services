package org.emsi.Credit_Service;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import feign.FeignException;
import feign.Request;

@SpringBootTest(properties = {"DISCOVERY_ENABLED=false", "credit.seed-data=false"})
@AutoConfigureMockMvc
class CreditServiceApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private CreditRequestRepository repository;

	@MockitoBean
	private CustomerRestClient customerRestClient;

	@BeforeEach
	void setUp() {
		repository.deleteAll();
		when(customerRestClient.findCustomerById(anyLong()))
				.thenAnswer(call -> new Customer(call.getArgument(0), "Imane", "imane@gmail.com"));
		Request request = Request.create(Request.HttpMethod.GET, "/api/customers/99", Map.of(), null,
				StandardCharsets.UTF_8, null);
		when(customerRestClient.findCustomerById(eq(99L)))
				.thenThrow(new FeignException.NotFound("Not Found", request, null, null));
	}

	@Test
	void exposesOpenApiDocumentation() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.info.title").value("Credit-Service API"))
				.andExpect(jsonPath("$.paths['/api/credits']").exists());
	}

	@Test
	void submitsPendingRequestWithReference() throws Exception {
		mockMvc.perform(post("/api/credits").contentType(MediaType.APPLICATION_JSON)
						.content("{\"customerId\":2,\"amount\":50000,\"durationMonths\":24}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.reference", matchesPattern("CR-\\d{8}-[A-Z0-9]{6}")))
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.channel").value("WEB"))
				.andExpect(jsonPath("$.submittedAt").exists())
				.andExpect(jsonPath("$.decidedAt").doesNotExist());
	}

	@Test
	void rejectsInvalidRequests() throws Exception {
		mockMvc.perform(post("/api/credits").contentType(MediaType.APPLICATION_JSON)
						.content("{\"customerId\":2,\"amount\":10,\"durationMonths\":500}"))
				.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/credits").contentType(MediaType.APPLICATION_JSON)
						.content("{\"customerId\":99,\"amount\":50000,\"durationMonths\":24}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void acceptedDecisionIsFinal() throws Exception {
		String reference = submit(1, 80000, 36);

		mockMvc.perform(post("/api/credits/{reference}/decision", reference).contentType(MediaType.APPLICATION_JSON)
						.content("{\"decision\":\"ACCEPTED\",\"reason\":\"Dossier complet\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ACCEPTED"))
				.andExpect(jsonPath("$.decisionReason").value("Dossier complet"))
				.andExpect(jsonPath("$.decidedAt").exists());

		mockMvc.perform(post("/api/credits/{reference}/decision", reference).contentType(MediaType.APPLICATION_JSON)
						.content("{\"decision\":\"REJECTED\",\"reason\":\"Changement d'avis\"}"))
				.andExpect(status().isConflict());

		mockMvc.perform(get("/api/credits/{reference}", reference))
				.andExpect(jsonPath("$.status").value("ACCEPTED"));
	}

	@Test
	void rejectionRequiresReason() throws Exception {
		String reference = submit(3, 20000, 12);

		mockMvc.perform(post("/api/credits/{reference}/decision", reference).contentType(MediaType.APPLICATION_JSON)
						.content("{\"decision\":\"REJECTED\",\"reason\":\"  \"}"))
				.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/credits/{reference}/decision", reference).contentType(MediaType.APPLICATION_JSON)
						.content("{\"decision\":\"REJECTED\",\"reason\":\"Revenus insuffisants\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REJECTED"));

		mockMvc.perform(post("/api/credits/{reference}/decision", "CR-UNKNOWN").contentType(MediaType.APPLICATION_JSON)
						.content("{\"decision\":\"ACCEPTED\"}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void listsRequestsByCustomerAndStatus() throws Exception {
		submit(1, 10000, 12);
		submit(1, 15000, 24);
		String other = submit(2, 30000, 48);
		decide(other, "ACCEPTED");

		mockMvc.perform(get("/api/credits/customer/{customerId}", 1))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[*].customerId", everyItem(is(1))));

		mockMvc.perform(get("/api/credits").param("status", "PENDING"))
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[*].status", everyItem(is("PENDING"))));
	}

	@Test
	void computesDashboardStatsForPeriod() throws Exception {
		submit(1, 10000, 12);
		decide(submit(2, 20000, 24), "ACCEPTED");
		decide(submit(3, 30000, 36), "REJECTED");

		String today = LocalDate.now().toString();
		mockMvc.perform(get("/api/credits/stats").param("from", today).param("to", today))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.total").value(3))
				.andExpect(jsonPath("$.pending").value(1))
				.andExpect(jsonPath("$.accepted").value(1))
				.andExpect(jsonPath("$.rejected").value(1))
				.andExpect(jsonPath("$.averageDecisionDelaySeconds").value(0));

		mockMvc.perform(get("/api/credits/stats").param("from", LocalDate.now().plusDays(1).toString()))
				.andExpect(jsonPath("$.total").value(0))
				.andExpect(jsonPath("$.averageDecisionDelaySeconds").doesNotExist());
	}

	private String submit(long customerId, int amount, int months) throws Exception {
		String body = mockMvc.perform(post("/api/credits").contentType(MediaType.APPLICATION_JSON)
						.content("{\"customerId\":%d,\"amount\":%d,\"durationMonths\":%d}".formatted(customerId, amount, months)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.reference");
	}

	private void decide(String reference, String decision) throws Exception {
		mockMvc.perform(post("/api/credits/{reference}/decision", reference).contentType(MediaType.APPLICATION_JSON)
						.content("{\"decision\":\"%s\",\"reason\":\"Test\"}".formatted(decision)))
				.andExpect(status().isOk());
	}
}
