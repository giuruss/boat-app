# The Boat App

A small full-stack web application in which authenticated users manage a fleet of boats. After logging in, users see a paginated list of boats, open a boat's detail view, and create, update or delete boats.

Current state: the backend API, the login and the Angular app (list, details, create, edit and delete) are built, with the optional features listed below. Account deactivation with back-channel logout is designed but not built (see Technical choices).

## Prerequisites

- To run the application: Docker with Docker Compose.
- To run the tests outside Docker: JDK 25 and a running Docker (the integration tests start PostgreSQL with Testcontainers). No Maven installation is needed: the project uses the Maven wrapper.
- To work on the frontend or run its tests: Node 24.

## Build and run

From the repository root:

```sh
docker compose up --build
```

This builds the backend and frontend images and starts PostgreSQL, the backend, Keycloak and the reverse proxy. Open the application at http://localhost:8080: the reverse proxy (nginx) serves the Angular app there and forwards the API, login and logout requests to the backend, which is not published on the host.

Every request needs a login: the app sends the browser to Keycloak's login page, where you log in as one of the test users below. The browser then holds a session, and the API answers in the same browser, for example at http://localhost:8080/api/boats; without a session, it answers 401. Logging out from the app ends the session in the application and in Keycloak, so the next login asks for the password again.

After login, the app opens on the boat list, newest first, ten boats per page. The page number is in the address (for example `/boats?page=2`), so a reload, or going back from a boat, keeps it. Each boat opens its details page, with Edit and Delete. Creating and editing use the same form, which shows a message under each invalid field, whether the browser or the backend finds the error. Deleting asks for confirmation first. An unknown address shows a "page not found" view. The header shows the logged-in user's name, read from `GET /api/me`, and the Log out button. The layout is one column, full width on a phone.

Above the list, a search finds the boats whose name or description contains the text typed, ignoring case. It runs when the form is submitted, not while typing. The search is in the address with the page number (for example `/boats?q=sea&page=2`), so a reload keeps it, and going back to the list from a boat, its edit form, or after deleting it returns to the same search results. The colours follow the operating system's light or dark setting.

Swagger UI, meant for developers, is at http://localhost:8080/swagger-ui.html, behind the same login. Its Try it out works for every endpoint, including those that change data, since it sends the CSRF token as the Angular app does. There are no roles, so any logged-in user can open it. A real production would disable it, with the properties `springdoc.swagger-ui.enabled` and `springdoc.api-docs.enabled` set to `false` (for example through the environment variables `SPRINGDOC_SWAGGERUI_ENABLED` and `SPRINGDOC_APIDOCS_ENABLED`), or restrict it to a developer role, which is not just a property: it needs a role in Keycloak and an access rule in `SecurityConfiguration`.

### Keycloak

Keycloak, the authorization server, is published on http://localhost:8180. Its `boat-app` realm is imported at startup from [keycloak/boat-app-realm.json](keycloak/boat-app-realm.json), with two test users:

| User | Password |
| --- | --- |
| `alice` | `alice` |
| `bob` | `bob` |

The administration console is at http://localhost:8180/admin (user `admin`, password `admin`).

This is a demo setup (see [decision record 0009](docs/decisions/0009-keycloak-setup.md)): Keycloak runs in development mode with in-memory storage, and all these passwords and the client secret are development-only values. Changes made in the administration console are lost whenever Keycloak restarts; to reset everything, run `docker compose down`, then `docker compose up`. Production would need Keycloak's production mode with HTTPS and a domain name, secrets outside the repository, and Keycloak's own database with backups.

To stop the application:

```sh
docker compose down
```

The database data is kept in a Docker volume between runs. To stop the application and delete the data:

```sh
docker compose down -v
```

### Frontend development

With the stack running, start Angular's development server, which reloads the page on every change:

```sh
cd frontend
npm ci
npm start
```

Then open http://localhost:4200. The development server forwards the API, login and logout paths to the reverse proxy on http://localhost:8080, which forwards them to the backend ([frontend/proxy.conf.json](frontend/proxy.conf.json)), so the browser sees the app and the API on one origin. For this, the realm file also accepts http://localhost:4200 as a development address for the login callback and the return after logout.

To run the frontend tests: `npm test -- --watch=false` in `frontend/`.

## Running the tests

```sh
cd backend
./mvnw verify
```

The tests use dummy Keycloak settings and never contact Keycloak. Running the backend itself outside Docker, for example from the IDE, needs the environment variables `KEYCLOAK_PUBLIC_URL`, `KEYCLOAK_INTERNAL_URL` and `KEYCLOAK_CLIENT_SECRET` (their values are in `docker-compose.yml`): they have no default, so the backend refuses to start without them, and a development value can never reach production by accident.

## Continuous integration

GitHub Actions runs the backend and frontend tests, builds the Docker images, then starts the stack with Docker Compose and runs a smoke test against the real images. The smoke test checks that the API refuses a request without a session (401, in Problem Details), that the login address redirects to Keycloak's login page with the expected redirect URI, and that the reverse proxy serves the Angular app, also for a client-side route opened directly.

It does not log in: a scripted login would have to fill in Keycloak's login form, so it would depend on the HTML of that page and break whenever Keycloak changes it. The login is checked by hand in the browser instead: open the login address, log in as a test user, and check that the API answers. A scripted login in the CI is a possible improvement.

## Technical choices

- **Architecture:** three tiers (an Angular app in the browser, a Spring Boot backend, a PostgreSQL database) plus Keycloak for login. The backend is organised in layers (controller, service, repository): with one entity and very little business logic, hexagonal or Clean Architecture would add code without any benefit today.
- **Packages:** code is organised by feature (one package per feature), with the controller, service and repository layers as classes inside it.
- **Java 25:** the current long-term support release, fully supported by Spring Boot 4.
- **Database:** PostgreSQL, with the schema managed by Flyway migrations, which PostgreSQL runs inside transactions.
- **Open-in-view disabled:** database access stays in the service layer, so no hidden lazy-loading queries run while the response is written, and a mistake shows up as a visible error instead.
- **Frontend:** Angular, which provides routing, forms with validation, and an HTTP client that adds the CSRF header automatically. Its classes, services and dependency injection resemble Spring Boot.
- **Frontend structure** ([0012](docs/decisions/0012-angular-frontend-structure-and-styling.md)): one form component for creating and editing, since both have the same two fields and rules; typed Reactive Forms, so the validation rules live in TypeScript and are unit tested without the HTML; the browser checks the backend's rules with the backend's messages, and the backend stays the reference. Plain CSS, with no UI library: Angular Material would add two dependencies and theming for one list, one form and one details view.
- **API:** REST endpoints under `/api/boats`, paginated by page number with a fixed order (newest first), and errors in the standard Problem Details format (RFC 9457), with the invalid fields listed. The list takes an optional search text, `q`, of at most 100 characters ([0013](docs/decisions/0013-boat-search.md)). `GET /api/me` gives the logged-in user's name, for the app's header.
- **Authentication:** OAuth 2.0 with OpenID Connect, with Keycloak as the authorization server. Users log in on Keycloak's own login page (Authorization Code flow).
- **Backend for Frontend:** the backend keeps the tokens in a server-side session; the browser holds only an HttpOnly session cookie, so no script in the page can steal an access or refresh token. Only the ID token passes through the browser, at logout, where it gives no access to the API ([0011](docs/decisions/0011-logout-from-the-angular-app.md)). Spring's CSRF protection covers the cookie.
- **Return after login:** after login, Spring sends the browser back to the page it asked for before. Only pages outside `/api/**` are remembered, such as Swagger UI, so a login started by the app lands on the boat list, never on an API address.
- **Reverse proxy:** nginx, in its own container, serves the compiled Angular app and forwards API, login, logout and Swagger UI requests to the backend, so both share one origin. It runs as a normal user rather than root. The backend builds its login addresses from the `X-Forwarded-*` headers that nginx sets, and is reachable only through the proxy: only the proxy and Keycloak are published on the host.
- **Account deactivation: designed, not built.** The chosen design is OpenID Connect Back-Channel Logout ([0006](docs/decisions/0006-account-deactivation-back-channel-logout.md)): when an administrator ends a user's session in Keycloak, Keycloak notifies the backend, which destroys the matching session immediately. Immediate deactivation is a requirement added for this project, beyond the mandatory features; it is not built for this delivery, and the limitation is documented instead. Today, a disabled user cannot log in again, but a session already open in the Boat App stays valid until 30 minutes of inactivity or a backend restart.

## Optional features

Everything mandatory came first, and the optional features at the end, with two exceptions built early: the first two below. Built:

- **Continuous integration** (GitHub Actions), built early because it protects all the mandatory work by catching regressions from the first day.
- **Swagger UI** (OpenAPI), added with the first endpoints so that the API could be tried during development; see Build and run.
- **Confirmation before deleting**, with the browser's own dialog: deleting cannot be undone, and it costs a few lines ([0012](docs/decisions/0012-angular-frontend-structure-and-styling.md)).
- **Search** by name or description ([0013](docs/decisions/0013-boat-search.md)): ignoring case, combined with the pagination and the fixed order, run on submit and kept in the address.
- **Dark mode**, following the operating system's setting (`prefers-color-scheme`): no toggle button, no TypeScript and no new dependency. The stylesheet's colour variables are redefined for dark mode, and the browser's own parts, such as form fields, scrollbars and the confirmation dialog, follow the same setting.
- **Accessibility work:**
  - Contrast checked with the WCAG formula for every text and background pair, in light and dark mode: at least 4.5:1 for text, and 3:1 for field borders and the focus ring. The check found the light field border below 3:1, and it was fixed.
  - Lighthouse accessibility audit in Chromium (desktop, light mode): 100 out of 100 on the boat list, a boat's page and the add form. It is an automatic audit only: the items Lighthouse lists for manual checking were not checked, and no full manual audit was done (no screen reader test), so full WCAG AA conformance is not claimed.

Not built: the **audit log**. It was the largest of the remaining optional features: a new table and its migration, a change to each write in the service (create, update and delete), and their tests. The remaining time went to a complete review and a global check of everything already built, rather than to one more optional feature.

## Known limits

- If the session expires (after 30 minutes of inactivity, by default) while a form is open, saving sends the browser to the login page, and the values typed are lost.
- After a login, the app opens on the boat list, not on the address that was opened before it (for example `/boats/12`). Remembering that address in the browser before the login is a possible improvement.
- The search does not ignore accents: "e" does not find "é".
- The search scans the whole table: a "contains" search starts with a wildcard (`LIKE '%sea%'`), which an ordinary index cannot serve. For a fleet of hundreds or a few thousand boats, that takes a few milliseconds; if the fleet grew large, a trigram index (PostgreSQL's `pg_trgm` extension) is a possible improvement, which keeps the same "contains" search, at the cost of a migration that adds the extension.
- Spring's default login page (`/login`) and its logout confirmation page (`/logout`) can be reached through the reverse proxy. They are harmless: the login page is reached only by typing its address or after a rare failed login, and shows a link to Keycloak and the error.

## Decision records

- [0001. Three-tier architecture with a layered backend](docs/decisions/0001-three-tier-layered-architecture.md)
- [0002. PostgreSQL](docs/decisions/0002-postgresql.md)
- [0003. Angular for the frontend](docs/decisions/0003-angular.md)
- [0004. Keycloak as the authorization server](docs/decisions/0004-keycloak.md)
- [0005. Login by redirection with a Backend for Frontend, behind a reverse proxy](docs/decisions/0005-backend-for-frontend.md)
- [0006. Account deactivation with back-channel logout](docs/decisions/0006-account-deactivation-back-channel-logout.md)
- [0007. Boat API contract](docs/decisions/0007-boat-api-contract.md)
- [0008. Boat API implementation choices](docs/decisions/0008-boat-api-implementation-choices.md)
- [0009. Keycloak setup: realm import, demo mode, two test users, no roles](docs/decisions/0009-keycloak-setup.md)
- [0010. nginx as the reverse proxy](docs/decisions/0010-nginx-reverse-proxy.md)
- [0011. Logout from the Angular app, and the ID token at logout](docs/decisions/0011-logout-from-the-angular-app.md)
- [0012. Angular frontend: structure, forms and styling](docs/decisions/0012-angular-frontend-structure-and-styling.md)
- [0013. Boat search](docs/decisions/0013-boat-search.md)

## AI usage

See [AI_USAGE.md](AI_USAGE.md) for how AI tools were used and how their output was validated.
