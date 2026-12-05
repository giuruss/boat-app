package ch.giuruss.boatapp.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import ch.giuruss.boatapp.TestcontainersConfiguration;

/**
 * Behind the reverse proxy, the addresses Spring builds use the browser's address, read from the X-Forwarded-*
 * headers set by nginx.
 * <p>
 * A full application context: the {@code @WebMvcTest} slice does not load the filter that reads these headers.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ForwardedHeadersIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void behindTheProxyTheCallbackAddressIsTheBrowserAddress() throws Exception {
		// As nginx forwards it: the request reaches the backend on another address, and the headers carry the
		// address the browser used (server.forward-headers-strategy in application.yml).
		String location = mockMvc.perform(get("/oauth2/authorization/keycloak")
				.header("X-Forwarded-Host", "localhost:8080")
				.header("X-Forwarded-Proto", "http"))
				// Not 302 Found as in BoatApiSecurityTest: with the forwarded headers, the answer is 303 See Other,
				// which the browser follows the same way.
				.andExpect(status().isSeeOther())
				.andReturn()
				.getResponse()
				.getHeader(HttpHeaders.LOCATION);

		MultiValueMap<String, String> query = UriComponentsBuilder.fromUriString(location).build().getQueryParams();
		assertThat(UriUtils.decode(query.getFirst("redirect_uri"), StandardCharsets.UTF_8))
				.isEqualTo("http://localhost:8080/login/oauth2/code/keycloak");
	}

}
