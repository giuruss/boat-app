# 0005. Login by redirection with a Backend for Frontend, behind a reverse proxy

- Status: Accepted
- Date: 2026-12-02

## Context

Users log in through Keycloak, with OAuth 2.0 and OpenID Connect (see [0004](0004-keycloak.md)). Opening the app must redirect to a login page, and the backend must accept only authenticated requests. The frontend is an Angular application running in the browser (see [0003](0003-angular.md)).

Two questions follow: how the user logs in, and where the tokens issued by Keycloak are kept.

## Decision

### Login by redirection

The login uses the Authorization Code flow: the user types the password on Keycloak's own login page, never in the application. This is the current recommended practice, and it matches the requirement that users are redirected to a login page.

### Tokens held by the backend (Backend for Frontend)

The Spring Boot backend is a confidential OAuth 2.0 client, using Spring Security's OAuth2 Client support:

1. After login, Keycloak redirects the browser to a backend address with a one-time code.
2. Spring exchanges the code for tokens with a POST request that includes its client secret, and keeps the tokens in a server-side session.
3. Spring redirects the browser to the Angular app with an HttpOnly session cookie.

Angular never sees a code or a token. The browser sends the session cookie automatically with every API call.

After login, each request is authenticated by the session alone, kept in the backend's memory (lost on restart; expires after 30 minutes of inactivity by default). The tokens serve only at login (identity and roles) and at logout (ending the Keycloak session). Nothing renews them, since the backend passes them to no other service, so the backend never asks Keycloak again during a session.

Why: the token never reaches the browser, so no script running in the page (cross-site scripting, for example through a compromised npm dependency) can steal it and reuse it elsewhere or later. Against malware on the user's computer, both this option and the rejected public client are equivalent, since malware could steal the session cookie too.

### Protection against cross-site request forgery

Cookies bring the risk of cross-site request forgery. It is handled by Spring's CSRF protection: a random token in an `XSRF-TOKEN` cookie, which Angular's HttpClient copies automatically into the `X-XSRF-TOKEN` header of every request that changes data. A malicious site cannot read the cookie, so its forged requests arrive without the header and are rejected.

### One origin behind a reverse proxy

Angular and the backend share the same origin (same protocol, host and port) behind a reverse proxy. Why: the browser's same-origin policy. Angular adds the CSRF header only to relative URLs, and the browser does not send the session cookie with calls to another origin unless CORS with credentials is configured on both sides (cookies across different domains are also increasingly blocked). One origin avoids that fragile setup.

The compiled Angular app is only static files (HTML, JavaScript, CSS) that a web server must deliver to the browser. The proxy runs in its own container and:

- serves the compiled Angular files, built once when the Docker image is built;
- forwards to the backend the API (`/api`), the login, OAuth2 callback and logout paths, and Swagger UI with its OpenAPI docs;
- returns Angular's `index.html` for every other path (single-page application fallback), so that client-side routes such as `/boats/12` work when opened directly or reloaded. Angular's router shows a "page not found" view for unknown routes.

The proxy is a simple router, not a gateway: it never knows who the user is, and authentication stays entirely in the backend.

Why a dedicated container: frontend, backend and authentication run as separate services started together by `docker compose up`, and a dedicated frontend container keeps concerns separate. Frontend and backend are built, tested and deployed independently, so a change in Angular does not rebuild the Java application, and vice versa.

No HTTPS locally: everything runs on localhost, and local certificates would trigger browser warnings. In production, the proxy would also terminate HTTPS.

## Alternatives considered

- **A custom login form in the application.** Rejected: it would rely on the password grant, which is deprecated.
- **The Angular app holds the tokens (public client).** Angular would keep the access token in memory and send it in the `Authorization: Bearer` header to a stateless resource server. Simpler, and it would not have required a shared origin (only a simpler CORS configuration in the backend, without cookies). Rejected: a malicious script running in the page could read the token, including a long-lived refresh token if long sessions were wanted. The Backend for Frontend is safer, and it moves the authentication complexity into Spring, where the developer's experience mainly lies, while keeping the Angular side thin.
- **No proxy: Spring Boot serves the compiled Angular files along with the API.** One container fewer and the same origin for free. Rejected: one Docker image mixing the Angular and Java builds, and frontend and backend always rebuilt and deployed together.

## Consequences

- API calls answer 401 instead of redirecting to the login page; Angular then sends the browser to the backend's login address.
- Logout also ends the Keycloak session.
- The backend becomes stateful. Fine here, but with several instances in production, sessions would have to be shared, for example with Spring Session and Redis; session affinity on the load balancer would be a simpler alternative.
- The Angular code must never bypass its built-in sanitisation (no `bypassSecurityTrust…` calls).
- The stack has one more container, the proxy, and the login is more complex than with a public client.

### Not to be confused with Keycloak's address

The proxy solves one problem only: one origin for Angular and the backend. It plays no role in the other address problem, one identity for Keycloak, which is solved by configuration alone (see [0004](0004-keycloak.md)). Keycloak is not behind the proxy: it keeps its own public address, and its configuration would be exactly the same without a proxy. Back-channel logout calls from Keycloak reach the backend directly inside the Docker network. The rejected alternative without a proxy would also have given the shared origin, but changed nothing for Keycloak.

### Still open

The proxy software is not decided yet: Caddy or nginx, the two web servers considered because each can both serve the compiled Angular files and forward requests to the backend. The choice will be recorded in a new decision record once made.
