package org.emsi.Config_Service;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConfigServiceApplicationTests {

	@Value("${local.server.port}")
	private int port;

	@Test
	void servesSharedAndServiceSpecificConfiguration() throws Exception {
		HttpResponse<String> response = get("/credit-service/default");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body())
				.contains("config-repo/credit-service.properties")
				.contains("credit.telegram.link-code-validity")
				.contains("config-repo/application.properties")
				.contains("eureka.client.service-url.defaultZone");
	}

	@Test
	void servesOnlySharedConfigurationToOtherServices() throws Exception {
		HttpResponse<String> response = get("/customer-service/default");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body())
				.contains("config-repo/application.properties")
				.doesNotContain("credit.telegram.link-code-validity");
	}

	private HttpResponse<String> get(String path) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
		return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
	}
}
