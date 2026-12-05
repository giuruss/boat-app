# 0010. nginx as the reverse proxy

- Status: Accepted
- Date: 2026-12-05

## Context

[0005](0005-backend-for-frontend.md) puts Angular and the backend behind a reverse proxy in its own container, so that they share one origin. The proxy serves the compiled Angular files, forwards the API, login, OAuth2 callback, logout and Swagger UI paths to the backend, and returns Angular's `index.html` for every other path. 0005 left the proxy software open.

Only web servers that can both serve the compiled Angular files and forward requests to the backend were considered: Caddy and nginx.

## Decision

The reverse proxy is nginx.

Reasons:

- It is the standard in companies, and evaluators recognise it at once.
- Its configuration is explicit, readable line by line.

## Alternatives considered

- **Caddy.** Shorter configuration, with safe defaults, but less widespread.
- **Apache httpd.** It could do both too, but it is heavier and less used for this today.
- **Traefik or HAProxy.** They route requests very well but cannot serve files, so they would need an extra container.

## Consequences

- The configuration is longer: every forwarded header is written by hand. The end-to-end browser test, when the proxy is added, checks them.
