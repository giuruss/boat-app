# 0004. Keycloak as the authorization server

- Status: Accepted
- Date: 2026-12-02

## Context

Only authenticated users may use the Boat App: opening the app redirects to a login page, and the backend accepts only authenticated requests. The whole stack must start with a single `docker compose up`, with no manual steps.

The developer wants a complete and realistic project, with real authentication: real user accounts and passwords and a real login page, close to what clients run in production.

## Decision

- Authentication uses OAuth 2.0 with OpenID Connect.
- The authorization server is Keycloak, running in its own container.

How the login itself works (login by redirection, tokens held by the backend) is described in [0005](0005-backend-for-frontend.md).

## Alternatives considered

- **A mock OAuth 2.0 server.** It would also issue valid signed tokens, but to anyone who types a name: it is a testing tool, not real authentication. The application code would be almost the same with both, so Keycloak's extra cost is mostly configuration.

## Consequences

- Keycloak adds a container and its configuration to the stack; the application code is almost the same as with a mock server.

### Keycloak addresses in Docker

Each service runs in its own container (proxy and frontend, backend, Keycloak, PostgreSQL), all on the same machine and in the same Docker Compose network.

Keycloak is contacted by two parties, from two places:

- **The browser** (login and logout pages) runs on the host machine and reaches Keycloak through the port Docker publishes: `http://localhost:8180`, mapped to Keycloak's internal port 8080 (port 8080 on the host is the application's).
- **The backend** (code exchange, user info, signing keys, back-channel logout) runs inside the Docker network and reaches Keycloak by its service name, `http://keycloak:8080`, since `localhost` inside a container means the container itself.

The pitfall: Keycloak writes its own address in every token (the issuer, `iss` claim), and the backend checks it. By default, Keycloak derives that address from each request, so the browser and the backend would see two different identities, and the login would fail.

The solution is configuration only:

- **One fixed public identity for Keycloak, `http://localhost:8180`**, written in every token whoever calls it: `KC_HOSTNAME` is set to that full URL, and `KC_HOSTNAME_BACKCHANNEL_DYNAMIC=true` keeps calls through the internal network working.
- **In Spring, where to reach Keycloak is configured separately from what to expect in the tokens.** The authorization and logout endpoints use the public address (the browser follows them). The token, user info and key set endpoints use the internal address (the backend calls them). The expected issuer is the public address.
- **No discovery from the public issuer URL**, which is unreachable from inside the container. The provider endpoints are set explicitly, and the issuer is still set so that ID tokens are checked (in a `ClientRegistration` bean if Spring's properties cannot express it without triggering discovery).

Only the proxy and Keycloak publish ports on the host machine, because the browser needs them. The backend and PostgreSQL are reachable only inside the Docker network.

Keycloak's addresses are environment variables defined in one place in `docker-compose.yml`, never hard-coded: `KEYCLOAK_PUBLIC_URL=http://localhost:8180` and `KEYCLOAK_INTERNAL_URL=http://keycloak:8080`. The same images then work in every environment. In production, browsers would arrive from the Internet through a domain name over HTTPS (for example `https://auth.example.com`), and only these values would change; the inside/outside principle stays the same.

### Not to be confused with the shared origin

This problem is independent of the reverse proxy described in [0005](0005-backend-for-frontend.md). The proxy gives Angular and the backend one origin; it plays no role here. Keycloak is not behind the proxy, and its configuration would be exactly the same without one.

### Still open

The following Keycloak details are not decided yet. They will be recorded in a new decision record once decided:

- whether Keycloak is configured automatically at startup from a file in the repository (realm import);
- whether a test user is provided and documented in the README;
- whether the application uses roles.
