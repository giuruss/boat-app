# AI usage

How AI tools were used in this project, how their output was validated, and what was not delegated. This file is updated as the project progresses.

## Tools

- **Claude (claude.ai):** used to discuss the design options and their trade-offs before any code: architecture, database, frontend framework, authentication, reverse proxy and account deactivation. I use it as a discussion partner: it lays out the options and their trade-offs, I make the decision. It then helps me write the prompts for Claude Code, and I review each prompt before sending it. Also used to review each text Claude Code produced. I challenged its arguments: for example, I rejected "already known" as a sufficient reason to pick MariaDB, and questioned the mock OAuth server before choosing Keycloak. I cross-checked some points with a second assistant, ChatGPT, which confirmed them. My own experience also weighed in (MariaDB and Testcontainers on a previous Spring project, Oracle in an enterprise setting).
- **Claude Code** (in the terminal; every change is reviewed before it is committed): drafts the decision records, the README and most of the code, from a local context file (`CLAUDE.md`) that records my decisions and working rules. That file is excluded from the repository. Some configuration files, such as `docker-compose.yml`, were drafted with Claude in the chat instead, and reviewed line by line.

The decision records and the reasoning in the README were drafted by Claude Code from decisions I made in discussions with Claude.

## Representative prompts

Prompts sent to Claude Code, verbatim.

Reviewing the draft of decision record 0001 (answering the points Claude Code raised):

```text
1. Keep the links: records 0002 to 0004 come in the next commits.
2. Yes, add this drawback under Consequences: in a layered backend, the services depend on the repositories, and therefore on JPA and its entities, so business logic is coupled to persistence. Moving to ports and adapters later would mean introducing port interfaces and separating domain objects from JPA entities: possible progressively, without a rewrite, but not free. Also add this drawback to the Architecture section of CLAUDE.md.

Then stop so I can review.
```

Asking for the backend project, with a breakdown first:

```text
Committed and pushed: step 1 (repository setup) is done.

Next: create the backend project, with Docker Compose and PostgreSQL from the start, as described in CLAUDE.md. Use Spring Initializr from the terminal (do not write the pom.xml by hand), in the backend/ folder, with only the dependencies listed in CLAUDE.md.

First propose a breakdown into small commits, and wait for my approval before creating anything.
```

Approving that breakdown (answering the questions Claude Code raised):

```text
Breakdown approved, with these answers:

0. Java version: use Java 25 (the current LTS, installed locally), not 21. Update CLAUDE.md accordingly, and add Java 25 with this reason to the README's Technical choices in the README commit: it is the current long-term support release, fully supported by Spring Boot 4.
1. Agreed on all four: keep the Flyway PostgreSQL support, the Testcontainers PostgreSQL module, TestcontainersConfiguration and TestBoatAppApplication; delete HELP.md and backend/.gitignore.
2. Option (a): publish the backend's port 8080 temporarily, with a comment in docker-compose.yml; it goes away when the proxy arrives.
3. Option (a): development-only credentials in docker-compose.yml, with a comment saying so.
4. Switch to application.yml.
5. Yes, add GitHub Actions as commit 5 of this step.
6. No decision record, and do not modify 0005 later: committed records are not rewritten. The compose comment and the commit that removes the port are enough.

Record these answers in CLAUDE.md. Then start with commit 1 only, and stop so I can review.
```

Asking for the GitHub Actions workflow:

```text
Commit 4 is done and pushed.

Now do commit 5 only: a GitHub Actions workflow in .github/workflows/ci.yml.
- Runs on every push and pull request to main, on ubuntu-latest.
- Sets up JDK 25 (Temurin) with the Maven cache.
- Runs ./mvnw --batch-mode verify in backend/ (the runner provides Docker, so Testcontainers works).
- Then runs docker compose build from the repository root, to check that the images build.
Use the current major versions of the official actions. Nothing else: no badge, no README change. Then stop so I can review.
```

## How AI output was validated

- I reviewed every decision record before committing it, and asked for corrections, for example:
  - adding the MariaDB contrast (schema changes not transactional) to 0002;
  - stating that hand-written SQL would need adjusting when switching database engines;
  - correcting an inaccurate claim that React and Vue need a library for HTTP calls (the browser provides `fetch`);
  - adding real drawbacks to 0001 and 0003;
  - removing a sentence from 0006 that would have become obsolete.
- Claude Code itself removed phrases from its drafts that were not backed by my recorded decisions.
- I ran `docker build`, `docker compose up` and the tests myself before each commit that changed the build or the code, and checked the CI log on GitHub.
- The README first said the API was reachable on port 8080, while the backend had no endpoint yet: corrected to say the backend is temporarily published there.
- I asked for `permissions: contents: read` in the CI workflow, so its token can only read the repository.
- I checked that `mvnw` is stored as executable in Git, so the CI can run it.
- I make small, obvious changes by hand, for example pinning the Testcontainers image to `postgres:18`.

## What was not delegated, and why

- **The decisions themselves and their reasons:** they shape the whole project, and I am accountable for them.
- **The development order.**
- **The commits:** I review every diff and commit myself. That is also why commit messages carry no `Co-Authored-By` line.
