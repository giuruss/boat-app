package ch.giuruss.boatapp.security;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.access.RequestMatcherDelegatingAccessDeniedHandler;
import org.springframework.security.web.authentication.logout.DelegatingLogoutSuccessHandler;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.AndRequestMatcher;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.servlet.HandlerExceptionResolver;

import tools.jackson.databind.json.JsonMapper;

/**
 * All the security configuration (decision records 0005 and 0006): login through Keycloak with the backend as a
 * confidential client (Backend for Frontend), a server-side session, and CSRF protection for the Angular app.
 */
@Configuration
public class SecurityConfiguration {

	private static final String REGISTRATION_ID = "keycloak";

	/** Where Keycloak sends the browser back after logout: the application's home page. */
	private static final String POST_LOGOUT_REDIRECT_URI = "{baseUrl}/";

	/**
	 * Every request needs a session. Without one, the API answers 401, so that Angular can send the browser to the
	 * login address; a browser asking for any other page is redirected to Keycloak's login page (other clients
	 * get the 401 too).
	 * <p>
	 * The 401, and the 403 for a missing or invalid CSRF token, are handed to Spring MVC's exception resolvers, so
	 * that {@code ApiExceptionHandler} writes them in Problem Details, like every other API error.
	 */
	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver,
			ClientRegistrationRepository clientRegistrationRepository, JsonMapper jsonMapper) {
		RequestMatcher api = PathPatternRequestMatcher.withDefaults().matcher("/api/**");
		AuthenticationEntryPoint apiEntryPoint = (request, response, exception) -> exceptionResolver
			.resolveException(request, response, null, exception);
		AccessDeniedHandler apiAccessDeniedHandler = (request, response, exception) -> exceptionResolver
			.resolveException(request, response, null, exception);
		LinkedHashMap<RequestMatcher, AccessDeniedHandler> accessDeniedHandlers = new LinkedHashMap<>();
		accessDeniedHandlers.put(api, apiAccessDeniedHandler);

		// Logout (POST /logout, with the CSRF token) ends the session here, then sends the browser to Keycloak's
		// logout endpoint, which ends the Keycloak session too and sends the browser back to the application.
		// Keycloak accepts only the return addresses listed in the realm file.
		// A browser form, such as Spring's logout confirmation page, gets a redirection to Keycloak. Angular asks for
		// JSON: a request from JavaScript cannot take the browser to Keycloak by following a redirection, so it
		// gets Keycloak's logout address and sends the browser there itself.
		OidcClientInitiatedLogoutSuccessHandler redirectToKeycloak = new OidcClientInitiatedLogoutSuccessHandler(
				clientRegistrationRepository);
		redirectToKeycloak.setPostLogoutRedirectUri(POST_LOGOUT_REDIRECT_URI);
		OidcClientInitiatedLogoutSuccessHandler keycloakAddressInJson = new KeycloakLogoutAddressInJson(
				clientRegistrationRepository, jsonMapper);
		keycloakAddressInJson.setPostLogoutRedirectUri(POST_LOGOUT_REDIRECT_URI);
		MediaTypeRequestMatcher asksForJson = new MediaTypeRequestMatcher(MediaType.APPLICATION_JSON);
		asksForJson.setIgnoredMediaTypes(Set.of(MediaType.ALL));
		LinkedHashMap<RequestMatcher, LogoutSuccessHandler> logoutSuccessHandlers = new LinkedHashMap<>();
		logoutSuccessHandlers.put(asksForJson, keycloakAddressInJson);
		DelegatingLogoutSuccessHandler keycloakLogout = new DelegatingLogoutSuccessHandler(logoutSuccessHandlers);
		keycloakLogout.setDefaultLogoutSuccessHandler(redirectToKeycloak);

		// After login, Spring sends the browser back to the request saved when the session was missing. Only a GET
		// request asking for a page outside the API is saved, such as Swagger UI. An API address, even typed in the
		// address bar, would bring the browser back to JSON instead of the app; without a saved request, the browser
		// lands on the app's home page. This rule replaces Spring's default one, so it states every condition.
		HttpSessionRequestCache requestCache = new HttpSessionRequestCache();
		MediaTypeRequestMatcher asksForAPage = new MediaTypeRequestMatcher(MediaType.TEXT_HTML);
		asksForAPage.setIgnoredMediaTypes(Set.of(MediaType.ALL));
		requestCache.setRequestMatcher(new AndRequestMatcher(
				PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/**"),
				new NegatedRequestMatcher(api), asksForAPage));

		http.authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
			.oauth2Login(Customizer.withDefaults())
			.requestCache(cache -> cache.requestCache(requestCache))
			.logout(logout -> logout.logoutSuccessHandler(keycloakLogout))
			// The token travels in the XSRF-TOKEN cookie, readable by Angular, which copies it into the
			// X-XSRF-TOKEN header of every request that changes data.
			.csrf(csrf -> csrf.spa())
			.exceptionHandling(exceptions -> exceptions.defaultAuthenticationEntryPointFor(apiEntryPoint, api)
				// The CSRF filter uses this handler too: set explicitly, so that it also covers CSRF errors.
				.accessDeniedHandler(new RequestMatcherDelegatingAccessDeniedHandler(accessDeniedHandlers,
						new AccessDeniedHandlerImpl())));
		return http.build();
	}

	/**
	 * Keycloak as the backend sees it (decision record 0004). The browser follows the authorization and logout
	 * endpoints, so they are on the public address; the backend calls the token, user info and key set endpoints itself, so they are on
	 * the internal address. Every token carries the public address as issuer, and Spring checks it.
	 * <p>
	 * Declared here rather than in Spring Boot's properties, which would ask Keycloak for its configuration through
	 * the issuer's public address, unreachable from inside the container.
	 * <p>
	 * {@code @Value} fails at startup when an environment variable is missing, instead of using a placeholder as an
	 * address.
	 */
	@Bean
	ClientRegistrationRepository clientRegistrationRepository(
			@Value("${boat-app.keycloak.public-url}") String publicUrl,
			@Value("${boat-app.keycloak.internal-url}") String internalUrl,
			@Value("${boat-app.keycloak.realm}") String realm,
			@Value("${boat-app.keycloak.client-id}") String clientId,
			@Value("${boat-app.keycloak.client-secret}") String clientSecret) {
		String publicRealmUrl = publicUrl + "/realms/" + realm;
		String internalEndpoints = internalUrl + "/realms/" + realm + "/protocol/openid-connect";
		ClientRegistration keycloak = ClientRegistration.withRegistrationId(REGISTRATION_ID)
			.clientName("Keycloak")
			.clientId(clientId)
			.clientSecret(clientSecret)
			.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
			.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
			.redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
			.scope("openid", "profile", "email")
			.authorizationUri(publicRealmUrl + "/protocol/openid-connect/auth")
			.tokenUri(internalEndpoints + "/token")
			.userInfoUri(internalEndpoints + "/userinfo")
			.jwkSetUri(internalEndpoints + "/certs")
			.issuerUri(publicRealmUrl)
			// Normally found by discovery: Keycloak's logout endpoint. The browser follows it: public address.
			.providerConfigurationMetadata(
					Map.of("end_session_endpoint", publicRealmUrl + "/protocol/openid-connect/logout"))
			// The user's name in Spring: readable in logs, and Keycloak does not let users change it by default.
			.userNameAttributeName("preferred_username")
			.build();
		return new InMemoryClientRegistrationRepository(keycloak);
	}

	/**
	 * Logout for Angular: the same Keycloak logout address as the redirection, sent as {@code { "logoutUrl": "…" }}
	 * with 200 OK.
	 */
	private static final class KeycloakLogoutAddressInJson extends OidcClientInitiatedLogoutSuccessHandler {

		private final JsonMapper jsonMapper;

		KeycloakLogoutAddressInJson(ClientRegistrationRepository clientRegistrationRepository, JsonMapper jsonMapper) {
			super(clientRegistrationRepository);
			this.jsonMapper = jsonMapper;
		}

		@Override
		public void onLogoutSuccess(HttpServletRequest request, HttpServletResponse response,
				Authentication authentication) throws IOException {
			String logoutUrl = determineTargetUrl(request, response, authentication);
			response.setStatus(HttpServletResponse.SC_OK);
			response.setContentType(MediaType.APPLICATION_JSON_VALUE);
			this.jsonMapper.writeValue(response.getOutputStream(), Map.of("logoutUrl", logoutUrl));
		}

	}

}
