# 0008. Boat API implementation choices

- Status: Accepted
- Date: 2026-12-04

## Context

[0007](0007-boat-api-contract.md) fixes the boat API contract: endpoints, identifiers, pagination, validation rules and error format. Implementing it raises choices the contract does not cover: how requests and responses are represented, how the creation date is set, how the code is tested, and a few smaller points.

## Decision

### Request and response records

**Decision:** the API uses separate records: `BoatRequest` (name, description, with Bean Validation) and `BoatResponse` (id, name, description, createdAt). The JPA entity never leaves the backend.

**Reasons:**

- The client cannot send the id or the creation date: these fields do not exist in the request.
- The API does not change when the entity changes.

**Alternative considered:** exposing the JPA entity directly in the API. Rejected for the reasons above.

### Creation date from an injected clock

**Decision:** the service sets `createdAt` from an injected `java.time.Clock`, which is UTC in production.

**Reasons:** tests use a fixed clock, so they can check exact dates and the order of boats reliably.

**Alternatives considered:**

- **Hibernate's `@CreationTimestamp`.** Rejected: tests cannot control the time.
- **A database default.** Rejected: the backend would have to read the row back.

### Test levels

**Decision:** each test level checks what it does best, without duplicates:

- **unit tests with Mockito** for the service logic (clock, trimming, boat not found);
- **`@WebMvcTest`** for the HTTP contract (status codes, JSON shape, every 400 and 404 case, Problem Details);
- **one or two integration tests per endpoint**, with `@SpringBootTest` and Testcontainers, for the normal path against a real PostgreSQL.

**Reasons:**

- Fewer tests to write, read and maintain.
- A change breaks one test, not three.
- When a test fails, its level shows at once which layer is at fault.

**Alternative considered:** testing the same cases at several levels. Rejected for the reasons above.

### Other choices

- **Schema check at startup** (`spring.jpa.hibernate.ddl-auto=validate`): a mismatch between the entity and the Flyway schema stops the application at startup, so the tests and the CI catch it, instead of a 500 error on the first request.
- **Fields the client should not send** (id, createdAt, unknown fields) are ignored, Spring's default: they have no effect, since `BoatRequest` does not contain them, and a typo on the name is caught by validation (the name is required).
- **Trimming:** the name and description are trimmed before saving, and an empty or blank description is stored as null, so there is one single way to say a boat has no description: clean data, and the search by name will work better.
- **Tie-breaker:** when two boats have the same creation date, the one with the higher id comes first, consistent with newest first.
- **Page parameters:** Spring's tolerant behaviour is kept (a size above 100 is limited to 100, a negative page is treated as 0), and a sort parameter is ignored: the order is always the fixed one. The page block of the response shows the size actually used.
- **Validation messages:** our own short messages in English, for example "Name is required." and "Name must be at most 100 characters.": clear and consistent, and they do not depend on the browser's language like Bean Validation's defaults.

## Consequences

- Flyway stays the only tool that changes the schema. Limit: the schema check does not check everything (for example column lengths).
- Strict rejection of unknown fields can be added later in one line if needed.
