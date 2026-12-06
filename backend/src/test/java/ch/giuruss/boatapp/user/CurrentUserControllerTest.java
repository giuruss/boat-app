package ch.giuruss.boatapp.user;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import ch.giuruss.boatapp.security.SecurityConfiguration;

/**
 * GET /api/me: the logged-in user's name, and 401 without a session.
 */
@WebMvcTest(CurrentUserController.class)
@Import(SecurityConfiguration.class)
class CurrentUserControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void answersTheLoggedInUsersName() throws Exception {
		// As after a Keycloak login: the user's name is preferred_username, not the sub identifier.
		OidcIdToken idToken = OidcIdToken.withTokenValue("the-id-token")
			.subject("5f0c2a4e-8d7b-4c1e-9a3f-2b6d8e1f4a7c")
			.claim("preferred_username", "alice")
			.build();
		DefaultOidcUser alice = new DefaultOidcUser(List.of(), idToken, "preferred_username");

		mockMvc.perform(get("/api/me").with(oidcLogin().oidcUser(alice)))
				.andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andExpect(content().json("""
						{ "username": "alice" }
						""", JsonCompareMode.STRICT));
	}

	@Test
	void withoutSessionIsA401ProblemDetail() throws Exception {
		mockMvc.perform(get("/api/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
	}

}
