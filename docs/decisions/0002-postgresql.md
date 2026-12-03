# 0002. PostgreSQL

- Status: Accepted
- Date: 2026-12-02

## Context

The backend needs a relational database to store the boats (see [0001](0001-three-tier-layered-architecture.md)). It accesses it through Spring Data JPA, and the schema must evolve in a controlled way.

## Decision

- The database is PostgreSQL.
- The schema is managed with Flyway migrations.

Reasons:

- PostgreSQL is widespread in enterprise and cloud environments.
- It follows the SQL standard closely.
- It runs Flyway migrations inside transactions: a migration that fails part-way is rolled back entirely. In MariaDB, schema-changing statements commit immediately, so a migration that fails part-way can leave the schema half-changed.

## Alternatives considered

- **MariaDB.** It would fit too, and the developer already knows it. PostgreSQL was preferred for the reasons above.

## Consequences

- Switching to another database engine later would cost little for the Java code, thanks to JPA. Hand-written SQL, such as the Flyway migrations, may use engine-specific syntax (for example for generated identifiers) and would need adjusting.
- Schema changes are versioned Flyway migrations in the repository.
