# AI usage

How AI tools were used in this project, how their output was validated, and what was not delegated. This file is updated as the project progresses.

## Tools

- **Claude (claude.ai):** used to discuss the design options and their trade-offs before any code: architecture, database, frontend framework, authentication, reverse proxy and account deactivation. I use it as a discussion partner: it lays out the options and their trade-offs, I make the decision. It then drafts many of the prompts I send to Claude Code, and I review each prompt before sending it. Also used as a second reviewer, beside Claude Code: it reviewed each text, plan, diff and permission prompt from Claude Code with me, and explained the concepts; I made the decisions. I challenged its arguments: for example, I rejected "already known" as a sufficient reason to pick MariaDB, and questioned the mock OAuth server before choosing Keycloak. I cross-checked some points with a second assistant, ChatGPT, which confirmed them. My own experience also weighed in (MariaDB and Testcontainers on a previous Spring project, Oracle in an enterprise setting).
- **Claude Code** (in the terminal; every change is reviewed before it is committed): drafts the decision records, the README and most of the code, from a local context file (`CLAUDE.md`) that records my decisions and working rules. That file is excluded from the repository. Claude Code also generates the Angular app: my experience is mainly in Java and Spring, and I had never written Angular. I validate the Angular app by testing it in the browser, use case by use case. Its permissions: only a fixed list of commands runs without asking: `git status`, `git diff` and `git log`; `ls`, `cat` and `grep`; `./mvnw verify`; and six Docker Compose commands: `build`, `up -d`, `up --build -d`, `down`, `ps` and `logs`. Everything else asks me first, including file edits, every other Git or Docker Compose command (such as `restart`, `start` or `run`), `curl` and any other network access, because of the risk of prompt injection; `docker compose down -v`, which deletes the data, is never allowed. The allow list is in a local settings file, kept out of Git. Some configuration files, such as `docker-compose.yml`, were drafted with Claude in the chat instead, and reviewed line by line.

The decision records and the reasoning in the README were drafted by Claude Code from decisions I made in discussions with Claude.

## Representative prompts

Prompts sent to Claude Code, verbatim.

Reviewing the draft of decision record 0001 (answering the points Claude Code raised):

```text
1. Keep the links: records 0002 to 0004 come in the next commits.
2. Yes, add this drawback under Consequences: in a layered backend, the services depend on the repositories, and therefore on JPA and its entities, so business logic is coupled to persistence. Moving to ports and adapters later would mean introducing port interfaces and separating domain objects from JPA entities: possible progressively, without a rewrite, but not free. Also add this drawback to the Architecture section of CLAUDE.md.

Then stop so I can review.
```

Approving the breakdown of the backend project setup (answering the questions Claude Code raised):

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

Asking for a plan before any file is written (the first endpoint, step 2):

```text
Commit 2 is done and pushed (e998147). Go on with commit 3 as planned in CLAUDE.md: the paginated GET /api/boats, springdoc for Swagger UI, and the README line about open-in-view.
Before writing any file, list in a few lines: the files you will create or change, how the page size limits and the fixed order are applied, the JSON shape of a page, and which test level checks what. Then wait for my approval.
[…]
```

Diagnosing an error on Keycloak's account page (step 3):

```text
In a private window, http://localhost:8180/realms/boat-app/account shows "Something went wrong. Sorry, an unexpected error has occurred.", before any login form. Find the cause in Keycloak's logs, explain it to me, and propose a fix before changing anything.
```

Refusing an inspection of the Spring Boot jars, and asking for a test that can prove the setting (step 3):

```text
Don't inspect the library jars: same rule as before, let the tests decide. Instead, move this test out of the @WebMvcTest slice into a @SpringBootTest with MockMvc, where the full auto-configuration is loaded. Reuse an existing @SpringBootTest class if one fits; otherwise tell me what you would create before creating it. Then run it with the setting (it must pass), and without the setting (it must fail with a redirect_uri that is not localhost:8080). Show me both results.
```

## How AI output was validated

- I reviewed every decision record before committing it, and asked for corrections, for example:
  - adding the MariaDB contrast (schema changes not transactional) to 0002;
  - stating that hand-written SQL would need adjusting when switching database engines;
  - correcting an inaccurate claim that React and Vue need a library for HTTP calls (the browser provides `fetch`);
  - adding real drawbacks to 0001 and 0003;
  - removing a sentence from 0006 that would have become obsolete.
- Claude Code itself removed phrases from its drafts that were not backed by my recorded decisions. At commit 5 of step 4, it removed its own comment claiming that a reload keeps the list page, since no test covered it, and turned it into a browser check, which I then confirmed.
- I ran `docker build`, `docker compose up` and the tests myself before each commit that changed the build or the code, and checked the CI log on GitHub.
- The README first said the API was reachable on port 8080, while the backend had no endpoint yet: corrected to say the backend is temporarily published there.
- I asked for `permissions: contents: read` in the CI workflow, so its token can only read the repository.
- I checked that `mvnw` is stored as executable in Git, so the CI can run it.
- I make small, obvious changes by hand, for example pinning the Testcontainers image to `postgres:18`.
- For the authentication step, Claude Code proposed a plan with options and recommendations, and I decided each point. For example, I moved back-channel logout after the frontend, against the proposed order, and I chose nginx over the recommended Caddy.
- Tests must really prove something:
  - An integration test compared the list of boats with `JsonCompareMode.LENIENT`, which ignores array order, so it would have passed with a wrong order: I asked for an explicit order check.
  - A test for the forwarded headers was first written in the `@WebMvcTest` slice, which does not load the filter that reads them, so it could never have proved the setting. I refused an inspection of the Spring Boot jars and had the test moved to a `@SpringBootTest`, then checked that it passes with the setting and fails without it.
  - I refused loosening an assertion to `is3xxRedirection()`, which accepts any redirection, and had the exact status asserted (`isSeeOther()`) once a failed run showed 303.
  - The logout for the Angular app was written test first: before the backend changed, one test showed that a form with the raw CSRF cookie value is refused (403), and the new logout test failed (302 instead of 200).
  - Swagger UI's CSRF test was run before the setting existed, to see it fail, then with the setting, to see it pass.
  - Before letting Claude Code change SecurityConfiguration, I asked it to run the new tests without the fix and show me which ones failed, and on which line: a test that never fails proves nothing. Only the test with an API address opened in the browser failed, so the bug did not come from Angular's calls, as the plan had assumed. I did the same at commit 6 of step 4: Claude Code noted it had not checked that the history test could fail, so I had it remove replaceUrl, saw the test fail, then had it put back.
  - For the search, I had the test that checks that `%` and `_` are matched literally first run against a temporary query without escaping, to see it fail; it failed on the `%` case. The temporary query was then removed.
- Diagnosis on evidence:
  - A filter was added to send the CSRF cookie, on a wrong diagnosis (the real cause of the missing cookie was test order). It was removed after an experiment showed that Spring's CSRF setup for single-page applications (`csrf().spa()`) already sends it.
  - Failing tests were corrected only on evidence, never weakened: one assumed an absolute `Location` header instead of a relative one, another a behaviour Spring does not have (it redirects only requests that ask for a page, so the test now sends `Accept: text/html`, with the same expected redirection).
  - The first CI run of the new smoke test failed. The cause (`read` returns 1 without a final newline, under `bash -e`) was reproduced before the fix, and the fixed step was run locally before pushing.
  - While diagnosing Keycloak's own account page, which the Boat App does not use, I refused the search for and installation of a headless browser, read the browser console myself (two 401 on Keycloak's account API), then stopped the investigation and checked the real login flow instead: the authorization address of the application's client returned a code and the expected issuer.
  - While planning the Angular page, Claude Code found that the planned logout form could not work with `csrf().spa()` (in a form field, Spring expects a masked CSRF token, which Angular never has). Of the two options it presented, I chose a JSON answer for Angular, built as its own backend commit before the Angular one. I then had the claim that Angular never sees a token nuanced, since the ID token travels through the browser at logout: see [decision record 0011](docs/decisions/0011-logout-from-the-angular-app.md).
  - Claude Code wrote, in a code comment and in its summary, that Back returns to where the user was. My browser check showed it returns to the right page, but at the top. I had the comment corrected rather than add code for it.
- Control over what Claude Code runs:
  - I refused an in-place edit of the test files with `perl` from the shell, and asked for every change through the file edit tool, so that I see each diff before it is applied.
  - When Claude Code kept inspecting library sources (six commands in a row), I stopped it and asked it to write the code and let the tests decide.
  - I refused a command that touched the Git index (`git add -N`, then `git reset`, only to list the new files), and asked for read-only Git commands instead.
- Reading the diffs: I refused an `application.yml` edit that inserted `server:` in the middle of `spring:`. It would silently have moved `spring.jpa.open-in-view` under `server:`: the YAML was valid, and Spring would have started without any error, ignoring the setting.
- Accessibility: while adding dark mode, I had the colour contrasts checked against the accessibility thresholds (4.5:1 for text, 3:1 for the borders of form fields). The check showed that the form field borders were too pale; I had them fixed in a separate commit, with their own colour, while decorative lines kept the old one.

## What was not delegated, and why

- **The decisions themselves and their reasons:** they shape the whole project, and I am accountable for them.
- **The development order:** it sets the priorities before the deadline: mandatory features first, optional ones at the end, with two exceptions built early: the CI, because it protects the rest, and Swagger UI, added with the first endpoint so that the API could be tried before the frontend existed.
- **The commits:** I review every diff, stage the files (`git add`) and commit myself. That is also why commit messages carry no `Co-Authored-By` line.
