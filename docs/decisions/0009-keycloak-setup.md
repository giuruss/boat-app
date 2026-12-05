# 0009. Keycloak setup: realm import, demo mode, two test users, no roles

- Status: Accepted
- Date: 2026-12-05

## Context

[0004](0004-keycloak.md) chose Keycloak as the authorization server and left three details open: whether Keycloak is configured automatically at startup from a file in the repository, whether test users are provided, and whether the application uses roles.

The whole stack must start with a single `docker compose up`, with no manual steps. Only authenticated requests may reach the API. The requirements allow even a mock OAuth 2.0 server, so a production-grade Keycloak is not expected.

## Decision

### Realm imported at startup

Keycloak imports the application's realm (its client and its users) at startup, from a JSON file in the repository.

Reasons: `docker compose up` is enough, with no manual step, and the configuration is versioned with the code.

### Development mode with Keycloak's built-in storage

Keycloak runs in development mode, with its built-in in-memory storage. The import recreates the realm and the test users at every start.

Reasons:

- A production-grade Keycloak is not expected, since the requirements allow even a mock OAuth 2.0 server.
- While the realm file is still changing, a persisted realm would make Keycloak ignore the file.

### Two test users

The realm contains two test users. Their development passwords are given in the README.

Reasons: two users show that the fleet is shared, and back-channel logout (see [0006](0006-account-deactivation-back-channel-logout.md)) can be tested by disabling one while the other keeps working.

### No roles

Every authenticated user can do everything.

Reason: the requirements only ask for authenticated requests.

## Alternatives considered

- **Configuring Keycloak by hand, or with a separate startup script.** Not chosen: the realm import needs no manual step, and the configuration lives in one versioned file.
- **Keycloak's data persisted, for example in PostgreSQL.** Not chosen for now, for the reasons above. It is a possible improvement.
- **Roles**, for example a role required to use the application. Not chosen: not required. They are a possible evolution.

## Consequences

- This is a demo setup. The README says so, and what production would need: production mode with HTTPS and a domain name, secrets outside the repository, and Keycloak's own database with backups.
- Changes made in Keycloak's admin console are lost whenever Keycloak restarts. The README explains how to reset: `docker compose down`, then `docker compose up`.
- Any account in the realm has full access to the application.
