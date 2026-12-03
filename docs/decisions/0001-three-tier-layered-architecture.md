# 0001. Three-tier architecture with a layered backend

- Status: Accepted
- Date: 2026-12-02

## Context

The Boat App is a small full-stack web application in which authenticated users manage a fleet of boats: a paginated list, a detail view, and creating, updating and deleting boats. The domain has a single entity, a boat (id, name, description, creation date), and very little business logic.

The application needs a user interface in the browser, a REST API, persistent storage, and a login.

## Decision

The system has three tiers, plus an authorization server for login:

- an Angular application running in the browser (see [0003](0003-angular.md));
- a Spring Boot backend exposing a REST API;
- a PostgreSQL database (see [0002](0002-postgresql.md));
- Keycloak as the authorization server (see [0004](0004-keycloak.md)).

The backend is organised in three layers:

- **controller** (web): HTTP endpoints;
- **service**: business logic;
- **repository**: persistence.

## Alternatives considered

- **Hexagonal architecture (ports and adapters) or Clean Architecture.** Rejected for now: with one entity and very little business logic, they would add interfaces, classes and mappings without any benefit today (YAGNI).

## Consequences

- Business logic is kept in the services. If the domain grows, the backend can therefore evolve progressively towards ports and adapters.
- Drawback: the services depend on the repositories, and therefore on JPA and its entities, so business logic is coupled to persistence. Moving to ports and adapters later would mean introducing port interfaces and separating domain objects from JPA entities: possible progressively, without a rewrite, but not free.
