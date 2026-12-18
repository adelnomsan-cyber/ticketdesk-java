# ADR 0001: Server-rendered MVC instead of a REST API with a SPA

- Status: accepted
- Date: 2026-12-18

## Context

The project is a portfolio piece for backend work: authorization, workflow rules, concurrency and tests. A
separate frontend would add a second build, a second deployment and a token or session story of its own.

## Decision

Use Spring MVC with Thymeleaf and Bootstrap, rendered on the server. No REST API, no JavaScript framework, no
CDN at runtime (Bootstrap is vendored in `src/main/resources/static/css`).

## Consequences

- Every request is a full page load, which keeps the authorization path simple and testable with MockMvc.
- The template cannot become the place where rights are decided: the service returns only what the caller may
  see, and a hidden ticket never reaches the template.
- Interactive behaviour is limited (no live updates). A real support tool would want a REST API for a future
  client; the service layer is already separated, so exposing it later is a contained change.
