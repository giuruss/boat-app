# 0003. Angular for the frontend

- Status: Accepted
- Date: 2026-12-02

## Context

The frontend runs in the browser (see [0001](0001-three-tier-layered-architecture.md)). It needs client-side routing, forms with validation and friendly messages, an HTTP client to call the REST API, explicit loading and error states, and a responsive layout.

React, Angular and Vue could all meet these requirements. The frontend is generated with AI, and the developer, whose experience is mainly in Java and Spring on the backend, must read, validate and explain that code.

## Decision

The frontend is written in Angular, in the `frontend/` folder, for two reasons.

**First reason (technical): Angular itself provides what the frontend needs.** Client-side routing, forms with validation, and an HTTP client are part of Angular, designed and released together. React needs external libraries for routing and form validation; Vue needs one for form validation (its router is official, but installed separately). Browsers provide `fetch` natively, so React and Vue can call the API without a library, but `fetch` is more basic: the CSRF header must be added by hand or through a library such as axios. Angular's HttpClient adds it automatically (see [0005](0005-backend-for-frontend.md)). Fewer external libraries means fewer compatibility issues, fewer choices to make and justify, and slightly less risk of a compromised or abandoned dependency.

Limit: React's and Vue's libraries are mature and widely used, so this argument is real but not decisive.

**Second reason, to decide between options that are otherwise equivalent: Angular resembles Spring Boot.** It uses classes, services, dependency injection, and decorators that look like Spring annotations (`@Injectable` for a service, much like `@Service`). It is an opinionated framework with a standard project structure. React relies on functions and hooks, a different way of thinking. This makes the generated code easier for the developer to read, validate and explain.

What this second reason is not:

- It is not about compatibility: all three frameworks talk to Spring the same way, through the REST API.
- It is not choosing a framework because it is already known: what is familiar is its concepts.

## Alternatives considered

- **React** and **Vue.** Both could meet the requirements. They were not rejected for being worse, but for the two reasons above.

## Consequences

- The frontend relies on Angular's own router, forms and HTTP client, with few external libraries.
- The generated frontend code is validated by testing it in the browser, use case by use case, including error cases and mobile layouts.
- Drawback: for a small application, Angular's opinionated structure means more files and boilerplate than Vue or React.
