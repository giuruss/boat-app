# 0011. Logout from the Angular app, and the ID token at logout

- Status: Accepted
- Date: 2026-12-05

## Context

[0005](0005-backend-for-frontend.md) keeps the tokens in the backend and says that Angular never sees a code or a token. Logout ends the session in the application and in Keycloak: the backend ends its own session, then sends the browser to Keycloak's logout endpoint, which ends the Keycloak session and sends the browser back to the application.

Logout is a POST request, protected against cross-site request forgery like every request that changes data. The CSRF protection is Spring's single-page application setup (`csrf().spa()`): the token travels in the `XSRF-TOKEN` cookie, and Spring accepts its raw value only in the `X-XSRF-TOKEN` header, which Angular's HttpClient adds. In a form field, Spring expects a masked token, which Angular never has. So the logout first planned, a browser form posted by Angular, cannot work.

## Decision

### Logout through Angular's HttpClient

Angular posts `/logout` through its HttpClient, which adds the CSRF header. For a request asking for JSON, the backend ends the session, then answers 200 OK with Keycloak's logout address (`{ "logoutUrl": "…" }`), and Angular sends the browser there. A request from JavaScript cannot take the browser to Keycloak by following a redirection, so the address comes back as data.

A browser form, such as Spring's logout confirmation page, still gets a redirection to the same address.

### The ID token at logout

Keycloak's logout address carries the ID token, as the `id_token_hint` parameter, as with any logout started by the application; with it, Keycloak ends its session without asking the user to confirm. The redirection already puts it in the browser's address bar; since the backend sends that address to Angular in JSON, the page's JavaScript can also read the ID token at that moment.

This nuances 0005: the code, the access token and the refresh token never reach the browser, but the ID token does, at logout. It gives no access to the API, and the application's session has already ended.

0005 is not rewritten: this record completes it.

## Alternatives considered

- **Spring's plain CSRF token handler**, which would accept the raw value of the cookie in a form field, so that the logout form would work. Not chosen: it drops the masking Spring adds to the token, and risks the `XSRF-TOKEN` cookie no longer being sent to Angular, which `csrf().spa()` handles.
- **Logout without `id_token_hint`.** Not chosen: Keycloak then asks the user to confirm the logout.
- **A custom server-side logout.** Not chosen: more security code.

## Consequences

- The backend answers logout in two ways: JSON for Angular, a redirection for a browser form. Tests cover both.
