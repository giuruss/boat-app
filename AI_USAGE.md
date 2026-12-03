# AI usage

How AI tools were used in this project, how their output was validated, and what was not delegated. This file is updated as the project progresses.

## Tools

- **Claude (claude.ai):** used to discuss the design options and their trade-offs before any code: architecture, database, frontend framework, authentication, reverse proxy and account deactivation. Also used to review each text Claude Code produced. I challenged its arguments: for example, I rejected "already known" as a sufficient reason to pick MariaDB, and questioned the mock OAuth server before choosing Keycloak. I cross-checked some points with a second assistant, ChatGPT, which confirmed them. My own experience also weighed in (MariaDB and Testcontainers on a previous Spring project, Oracle in an enterprise setting).
- **Claude Code** (in the terminal, in manual mode: every file change approved one by one): drafts the decision records, the README and the code, from a local context file (`CLAUDE.md`) that records my decisions and working rules. That file is excluded from the repository.

The decision records and the reasoning in the README were drafted by Claude Code from decisions I made in discussions with Claude.

## Representative prompts

Prompts sent to Claude Code, verbatim.

Approving the breakdown of the repository setup into commits (answering the questions Claude Code raised):

```text
Breakdown approved. Answers:
1. Yes, add AI_USAGE.md as a separate commit (commit 9).
2. None of these: no LICENSE, no ADR template, no extra .gitignore entries.
3. Yes: 0004 and 0005 state plainly what is still open.
4. Leave the Co-Authored-By line out; AI_USAGE.md will mention it.

One more point: the decisions were made on 2 December 2026, so the decision records 0001 to 0006 carry that date.

Start with commit 1 only, then stop so I can review the diff and commit.
```

Reviewing the draft of decision record 0001 (answering the points Claude Code raised):

```text
1. Keep the links: records 0002 to 0004 come in the next commits.
2. Yes, add this drawback under Consequences: in a layered backend, the services depend on the repositories, and therefore on JPA and its entities, so business logic is coupled to persistence. Moving to ports and adapters later would mean introducing port interfaces and separating domain objects from JPA entities: possible progressively, without a rewrite, but not free. Also add this drawback to the Architecture section of CLAUDE.md.

Then stop so I can review.
```

Asking for the summary of the technical choices in the README:

```text
Committed and pushed. Your points on 0006 were fine.

Now do commit 8 only: fill the Technical choices section of README.md with a short summary of decisions 0001 to 0006, and the Decision records section with links to them. Keep it concise: the details stay in the records. Then stop so I can review.
```

## How AI output was validated

- I reviewed every decision record before committing it, and asked for corrections, for example:
  - adding the MariaDB contrast (schema changes not transactional) to 0002;
  - stating that hand-written SQL would need adjusting when switching database engines;
  - correcting an inaccurate claim that React and Vue need a library for HTTP calls (the browser provides `fetch`);
  - adding real drawbacks to 0001 and 0003;
  - removing a sentence from 0006 that would have become obsolete.
- Claude Code itself removed phrases from its drafts that were not backed by my recorded decisions.

## What was not delegated, and why

- **The decisions themselves and their reasons:** they shape the whole project, and I am accountable for them.
- **The development order.**
- **The commits:** I review every diff and commit myself. That is also why commit messages carry no `Co-Authored-By` line.
