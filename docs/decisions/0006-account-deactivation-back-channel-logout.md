# 0006. Account deactivation with back-channel logout

- Status: Accepted
- Date: 2026-12-02

## Context

With the Backend for Frontend (see [0005](0005-backend-for-frontend.md)), each request is authenticated by a server-side session alone, and the backend never asks Keycloak again during a session. The session expires only after a period of inactivity, so an active session never expires.

Requirement set by the developer: deactivating a user must be effective and immediate. Without anything more, a disabled user would stay logged in to the Boat App as long as their session lives.

## Decision

The backend supports OpenID Connect Back-Channel Logout, which Spring Security supports natively:

1. An administrator ends a user's session in Keycloak, for example after disabling the account.
2. Keycloak notifies the backend directly, server to server.
3. Spring destroys the matching session.
4. At the next request to the backend, the user is sent back to Keycloak's login page, which refuses a disabled account.

The Keycloak client gets a back-channel logout URL reachable inside the Docker network (see [0004](0004-keycloak.md)).

This is implemented once the login works end to end.

## Alternatives considered

- **Accepting the limit.** Rejected: too weak for the requirement.
- **A periodic renewal check in the backend**, as a small custom filter. Not chosen: the delay can reach the access token lifetime, it is custom security code to test, and it depends more on Keycloak's availability, unless only an explicit refusal disconnects the user.
- **A gateway** (for example Spring Cloud Gateway) in front of a separate stateless API, relaying the access token and renewing it natively. This is the standard full Backend for Frontend, but it is not immediate either, and it means a second application to build, configure and run: too heavy for the deadline, and not needed with one API and one client. This gateway is not the reverse proxy of [0005](0005-backend-for-frontend.md), which is a simple router that never knows who the user is.

## Consequences

- Residual risk: if the logout message is lost (network failure), the session stays open as long as the user stays active. The Keycloak session is already gone, so the message cannot be sent again; only a backend restart would end the session, along with every other session.
- Production evolutions, not built here: the periodic check as a safety net for lost messages; a gateway if other APIs or other clients (for example a mobile app) arrive. Moving to a gateway would change only the security configuration, not the business code.
- To keep that evolution cheap: all security configuration lives in one class, and business code never uses the HTTP session directly (it reads the user from Spring Security's authenticated principal).
