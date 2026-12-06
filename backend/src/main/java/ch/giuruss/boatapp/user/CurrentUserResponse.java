package ch.giuruss.boatapp.user;

/**
 * The logged-in user, as the API returns it: only the username, which the app shows in its header.
 */
public record CurrentUserResponse(String username) {
}
