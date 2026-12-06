package ch.giuruss.boatapp.user;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Parameter;

/**
 * Who is logged in, for the app's header. Like every /api address, it answers 401 without a session.
 */
@RestController
class CurrentUserController {

	/**
	 * The name comes from Spring Security's authenticated user, not from the HTTP session (decision record 0006):
	 * Keycloak's preferred_username, set as the user's name in {@code SecurityConfiguration}.
	 */
	@GetMapping("/api/me")
	CurrentUserResponse me(@Parameter(hidden = true) Authentication authentication) {
		return new CurrentUserResponse(authentication.getName());
	}

}
