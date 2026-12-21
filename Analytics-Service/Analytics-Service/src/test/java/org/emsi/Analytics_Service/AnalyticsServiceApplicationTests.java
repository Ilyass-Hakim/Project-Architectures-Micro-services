package org.emsi.Analytics_Service;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"DISCOVERY_ENABLED=false", "spring.kafka.streams.auto-startup=false",
		"analytics.create-topic=false"})
@AutoConfigureMockMvc
class AnalyticsServiceApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void exposesOpenApiDocumentationWithoutToken() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.info.title").value("Analytics-Service API"))
				.andExpect(jsonPath("$.paths['/api/analytics/accounts']").exists());
	}

	@Test
	void restrictsAnalyticsToAdvisors() throws Exception {
		mockMvc.perform(get("/api/analytics/accounts"))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/analytics/accounts").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
				.andExpect(status().isForbidden());
	}

	@Test
	void answersServiceUnavailableWhileStreamsAreStopped() throws Exception {
		mockMvc.perform(get("/api/analytics/accounts").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADVISOR"))))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.status").value(503));
	}
}
