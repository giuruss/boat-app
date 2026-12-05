package ch.giuruss.boatapp.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import ch.giuruss.boatapp.TestcontainersConfiguration;

/**
 * Swagger UI is behind the login, and sends the CSRF token, so that Try it out works for the requests that change
 * data.
 * <p>
 * A full application context: the {@code @WebMvcTest} slice does not load springdoc.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SwaggerUiIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void swaggerUiWithoutSessionIsRedirectedToTheLoginAddress() throws Exception {
		mockMvc.perform(get("/swagger-ui.html").accept(MediaType.TEXT_HTML))
				.andExpect(status().isFound())
				.andExpect(header().string(HttpHeaders.LOCATION, "/oauth2/authorization/keycloak"));
	}

	@Test
	void apiDocsWithoutSessionAreRefused() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void swaggerUiCopiesTheCsrfCookieIntoTheHeaderSpringExpects() throws Exception {
		// This checks springdoc's output: the script that starts Swagger UI includes the code that copies the
		// XSRF-TOKEN cookie into the X-XSRF-TOKEN header (springdoc.swagger-ui.csrf in application.yml). The script
		// runs in the browser: only Try it out in the browser shows that the requests are accepted.
		mockMvc.perform(get("/swagger-ui/swagger-initializer.js").with(oidcLogin()))
				.andExpect(status().isOk())
				.andExpect(content().string(Matchers.containsString("X-XSRF-TOKEN")));
	}

}
