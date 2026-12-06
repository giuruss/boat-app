package ch.giuruss.boatapp.boat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.OidcLoginRequestPostProcessor;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.MethodMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import ch.giuruss.boatapp.security.SecurityConfiguration;

/**
 * The security rules, seen through the boat API: 401 and 403 in Problem Details, the CSRF cookie for Angular, the
 * redirections to Keycloak's login page, and the logout. Keycloak's addresses are the dummy values of the test
 * configuration.
 */
@WebMvcTest(BoatController.class)
@Import(SecurityConfiguration.class)
class BoatApiSecurityTest {

	private static final String BOAT = """
			{ "name": "Sea Breeze" }
			""";

	/** The session attribute where Spring's {@code HttpSessionRequestCache} keeps the saved request. */
	private static final String SAVED_REQUEST = "SPRING_SECURITY_SAVED_REQUEST";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ClientRegistrationRepository clientRegistrationRepository;

	@MockitoBean
	private BoatService boatService;

	@Test
	void apiWithoutSessionIsA401ProblemDetail() throws Exception {
		mockMvc.perform(get("/api/boats"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(content().json("""
						{ "title": "Unauthorized", "status": 401, "detail": "Authentication is required." }
						""", JsonCompareMode.STRICT));
		verifyNoInteractions(boatService);
	}

	@Test
	void changeWithoutCsrfTokenIsA403ProblemDetail() throws Exception {
		mockMvc.perform(post("/api/boats").with(oidcLogin())
				.contentType(MediaType.APPLICATION_JSON).content(BOAT))
				.andExpect(status().isForbidden())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(content().json("""
						{ "title": "Forbidden", "status": 403, "detail": "The CSRF token is missing or invalid." }
						""", JsonCompareMode.STRICT));
		verifyNoInteractions(boatService);
	}

	@Test
	void changeWithAnInvalidCsrfTokenIsA403ProblemDetail() throws Exception {
		mockMvc.perform(post("/api/boats").with(oidcLogin()).with(csrf().useInvalidToken())
				.contentType(MediaType.APPLICATION_JSON).content(BOAT))
				.andExpect(status().isForbidden())
				.andExpect(content().json("""
						{ "title": "Forbidden", "status": 403, "detail": "The CSRF token is missing or invalid." }
						""", JsonCompareMode.STRICT));
		verifyNoInteractions(boatService);
	}

	// A fresh context: Spring Security's csrf() test helper, used by other tests, replaces the CSRF token
	// repository of the shared context with one that writes no cookie.
	@Test
	@DirtiesContext(methodMode = MethodMode.BEFORE_METHOD)
	void csrfTokenCookieIsReadableByAngular() throws Exception {
		mockMvc.perform(get("/api/boats").with(oidcLogin()))
				.andExpect(status().isOk())
				.andExpect(cookie().exists("XSRF-TOKEN"))
				.andExpect(cookie().httpOnly("XSRF-TOKEN", false));
	}

	@Test
	void browserAskingForAPageWithoutSessionIsRedirectedToTheLoginAddress() throws Exception {
		// Spring redirects only requests that look like a browser asking for a page.
		mockMvc.perform(get("/").accept(MediaType.TEXT_HTML))
				.andExpect(status().isFound())
				.andExpect(header().string(HttpHeaders.LOCATION, "/oauth2/authorization/keycloak"));
	}

	// After login, Spring sends the browser back to the request saved when the session was missing. An API address
	// must never be saved: the browser would land on JSON (/api/boats?continue) instead of the app.
	@Test
	void apiCallFromAngularWithoutSessionIsNotSavedForAfterLogin() throws Exception {
		MockHttpSession session = new MockHttpSession();

		// Angular's HttpClient default Accept header.
		mockMvc.perform(get("/api/boats").session(session)
				.header(HttpHeaders.ACCEPT, "application/json, text/plain, */*"))
				.andExpect(status().isUnauthorized());

		assertThat(session.getAttribute(SAVED_REQUEST)).isNull();
	}

	@Test
	void apiAddressOpenedInTheBrowserWithoutSessionIsNotSavedForAfterLogin() throws Exception {
		MockHttpSession session = new MockHttpSession();

		// A browser's Accept header when the address is typed in the address bar.
		mockMvc.perform(get("/api/boats").session(session)
				.header(HttpHeaders.ACCEPT, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"))
				.andExpect(status().isUnauthorized());

		assertThat(session.getAttribute(SAVED_REQUEST)).isNull();
	}

	@Test
	void pageAskedWithoutSessionIsStillSavedForAfterLogin() throws Exception {
		MockHttpSession session = new MockHttpSession();

		// Swagger UI opened before login: the browser comes back to it after login.
		mockMvc.perform(get("/swagger-ui.html").session(session).accept(MediaType.TEXT_HTML))
				.andExpect(status().isFound());

		assertThat(session.getAttribute(SAVED_REQUEST)).isNotNull();
	}

	@Test
	void loginAddressRedirectsToKeycloakPublicLoginPage() throws Exception {
		String location = mockMvc.perform(get("/oauth2/authorization/keycloak"))
				.andExpect(status().isFound())
				.andReturn()
				.getResponse()
				.getHeader(HttpHeaders.LOCATION);

		UriComponents redirect = UriComponentsBuilder.fromUriString(location).build();
		// The browser follows this address: Keycloak's public address, not the internal one.
		assertThat(redirect.getScheme() + "://" + redirect.getHost() + redirect.getPath())
				.isEqualTo("http://public.keycloak.test/realms/boat-app/protocol/openid-connect/auth");
		MultiValueMap<String, String> query = redirect.getQueryParams();
		assertThat(decoded(query.getFirst("response_type"))).isEqualTo("code");
		assertThat(decoded(query.getFirst("client_id"))).isEqualTo("boat-app-backend");
		assertThat(decoded(query.getFirst("scope"))).isEqualTo("openid profile email");
		assertThat(decoded(query.getFirst("redirect_uri"))).isEqualTo("http://localhost/login/oauth2/code/keycloak");
	}

	@Test
	void logoutFromABrowserFormEndsTheSessionThenRedirectsToKeycloakLogout() throws Exception {
		MockHttpSession session = new MockHttpSession();

		// As Spring's logout confirmation page sends it.
		String location = mockMvc.perform(post("/logout").session(session).with(csrf())
				.accept(MediaType.TEXT_HTML)
				.with(oidcLoginWithIdToken()))
				.andExpect(status().isFound())
				.andReturn()
				.getResponse()
				.getHeader(HttpHeaders.LOCATION);

		assertThat(session.isInvalid()).isTrue();
		assertIsKeycloakLogoutAddress(location);
	}

	// A fresh context, with the real CSRF token repository (see csrfTokenCookieIsReadableByAngular).
	@Test
	@DirtiesContext(methodMode = MethodMode.BEFORE_METHOD)
	void logoutFromAngularEndsTheSessionThenAnswersKeycloakLogoutAddress() throws Exception {
		MockHttpSession session = new MockHttpSession();

		// As Angular's HttpClient sends it: the raw value of the XSRF-TOKEN cookie, copied into the X-XSRF-TOKEN
		// header, and its default Accept header. A request from JavaScript cannot follow a redirection to Keycloak
		// with the browser, so Angular gets the address and sends the browser there itself.
		String body = mockMvc.perform(post("/logout").session(session)
				.cookie(new Cookie("XSRF-TOKEN", "the-csrf-token"))
				.header("X-XSRF-TOKEN", "the-csrf-token")
				.header(HttpHeaders.ACCEPT, "application/json, text/plain, */*")
				.with(oidcLoginWithIdToken()))
				.andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andReturn()
				.getResponse()
				.getContentAsString();

		assertThat(session.isInvalid()).isTrue();
		assertIsKeycloakLogoutAddress(JsonPath.read(body, "$.logoutUrl"));
	}

	// Why Angular does not log out with a plain form: in a form field, Spring expects a masked CSRF token, which
	// Angular never has; it accepts the raw cookie value only in the header.
	@Test
	@DirtiesContext(methodMode = MethodMode.BEFORE_METHOD)
	void logoutFormWithTheRawCookieValueIsRefused() throws Exception {
		MockHttpSession session = new MockHttpSession();

		mockMvc.perform(post("/logout").session(session)
				.cookie(new Cookie("XSRF-TOKEN", "the-csrf-token"))
				.param("_csrf", "the-csrf-token")
				.accept(MediaType.TEXT_HTML)
				.with(oidcLogin()))
				.andExpect(status().isForbidden());

		assertThat(session.isInvalid()).isFalse();
	}

	@Test
	void logoutWithoutCsrfTokenIsRefused() throws Exception {
		MockHttpSession session = new MockHttpSession();

		// Otherwise any site could log the user out with a hidden form.
		mockMvc.perform(post("/logout").session(session).with(oidcLogin()))
				.andExpect(status().isForbidden());

		assertThat(session.isInvalid()).isFalse();
	}

	private OidcLoginRequestPostProcessor oidcLoginWithIdToken() {
		return oidcLogin().clientRegistration(clientRegistrationRepository.findByRegistrationId("keycloak"))
			.idToken(token -> token.tokenValue("the-id-token"));
	}

	private static void assertIsKeycloakLogoutAddress(String address) {
		UriComponents logout = UriComponentsBuilder.fromUriString(address).build();
		// The browser follows this address: Keycloak's public address, not the internal one.
		assertThat(logout.getScheme() + "://" + logout.getHost() + logout.getPath())
				.isEqualTo("http://public.keycloak.test/realms/boat-app/protocol/openid-connect/logout");
		MultiValueMap<String, String> query = logout.getQueryParams();
		assertThat(decoded(query.getFirst("id_token_hint"))).isEqualTo("the-id-token");
		assertThat(decoded(query.getFirst("post_logout_redirect_uri"))).isEqualTo("http://localhost/");
	}

	private static String decoded(String queryParameter) {
		return UriUtils.decode(queryParameter, StandardCharsets.UTF_8);
	}

}
