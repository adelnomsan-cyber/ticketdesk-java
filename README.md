# TicketDesk

A secure internal IT service desk: employees raise support requests, the support team claims and resolves
them, and administrators manage accounts, categories and SLA reporting. Built with Java, Spring Boot and
PostgreSQL as a portfolio project for the German *Fachinformatiker/in – Anwendungsentwicklung* route.

**Repository:** https://github.com/adelnomsan-cyber/ticketdesk-java
**Walkthrough with screenshots (opens on a phone):** https://adelnomsan-cyber.github.io/ticketdesk-java/
**Status:** MVP complete, all acceptance tests passing (`./mvnw verify`). The running application is local
only; there is no public live instance, because a Spring Boot service with PostgreSQL needs a server that
this project does not pay for. The GitHub Pages link above is a static walkthrough, not the running app.

---

## 1. Problem and audience

An internal IT department receives support requests by e-mail and chat. Nobody knows who is responsible,
response deadlines are missed silently and there is no reliable record of what changed. TicketDesk replaces
that with one workflow: a ticket has an owner, a status, an SLA deadline per priority and an audit trail.

Audience: the IT support team and its requesters in a small to mid-sized organisation. The project is also
the working sample for the backend topics of an application-developer apprenticeship: authorization,
workflow rules, concurrency and automated tests.

## 2. Demo

![Requester dashboard](docs/screenshots/02-requester-dashboard.png)

The full walkthrough with twelve screenshots (login, requester dashboard, ticket form, ticket detail for a
requester and for an agent, agent queue, SLA report, accounts, audit, categories, mobile view) is the static
site in [`docs/index.html`](docs/index.html), published at
https://adelnomsan-cyber.github.io/ticketdesk-java/. All screenshots come from the running application with
the seeded demo data in this repository.

Demo accounts (password from `DEMO_PASSWORD`, default `TicketDesk#2026`):

| Account | Role | What it shows |
| --- | --- | --- |
| `requester1@ticketdesk.local` | Requester | own tickets, create a ticket, reopen a resolved ticket |
| `requester2@ticketdesk.local` | Requester | a second requester for the isolation tests |
| `agent1@ticketdesk.local` | Agent | queue, claim, comments and internal notes, resolve |
| `agent2@ticketdesk.local` | Agent | second agent for the concurrent-claim test |
| `admin@ticketdesk.local` | Admin | accounts, categories, SLA report, CSV export, audit |
| `disabled@ticketdesk.local` | Requester | a disabled account, rejected at login |

## 3. Main features and scope

| ID | Requirement | Where it lives |
| --- | --- | --- |
| TD-01 | Login/logout, role-based landing pages, secure session, seeded demo users, admin creates and disables accounts | `auth/`, `users/`, `config/SecurityConfig` |
| TD-02 | Ticket form (title, description, category, priority), server-generated reference and timestamps, search, filter, pagination | `tickets/web/TicketController`, `tickets/service/TicketService` |
| TD-03 | Assignment, status changes, public comments and private agent notes; requesters never see internal notes | `tickets/service/TicketService`, `tickets/persistence/CommentRepository` |
| TD-04 | SLA dashboard: open count, overdue count, median resolution time per priority, deadlines in UTC | `reports/` |
| TD-05 | Audit record of assignment, status and role changes; CSV export restricted to administrators | `audit/`, `reports/web/ReportController` |
| TD-06 | Attachments on a ticket: screenshots, logs, PDFs and ZIPs, type-checked by their bytes, readable only by people who may read the ticket | `tickets/service/AttachmentService`, `tickets/web/AttachmentController` |

Workflow: `OPEN -> IN_PROGRESS -> RESOLVED -> CLOSED`, plus `RESOLVED -> OPEN` for the requester inside seven
days, which resets the deadline using the current priority. `OPEN -> CLOSED` is never allowed. SLA budgets are
calendar hours: P1 4 h, P2 24 h, P3 72 h, P4 168 h. No business-hour calendars in the MVP.

Out of scope for this MVP: e-mail notifications, business-hour SLA, REST/OpenAPI endpoints, multi-team routing
per category, password self-service, and a hosted production deployment.

## 4. Architecture and trade-offs

```
Browser -> Spring MVC controller -> service + policy -> Spring Data JPA -> PostgreSQL
                                     \-> audit (same transaction)
```

Server-rendered Thymeleaf pages keep the focus on backend engineering; the authorization rules are enforced
in the service layer, never in the template. Status rules live in one pure class (`TicketPolicy`) that takes
the current time as an argument, and every timestamp comes from an injected `Clock`, which is what makes the
SLA behaviour testable. The full diagram, package layout and data model are in
[`docs/architecture.md`](docs/architecture.md).

Decisions and their trade-offs are recorded in [`docs/adr/`](docs/adr/):

1. [Server-rendered MVC instead of a REST API plus SPA](docs/adr/0001-server-rendered-mvc.md)
2. [Session authentication with Argon2id instead of JWT](docs/adr/0002-session-authentication.md)
3. [Atomic conditional UPDATE for claiming, optimistic locking for the rest](docs/adr/0003-atomic-claim.md)
4. [Calendar-hour SLA with an injected clock](docs/adr/0004-calendar-hour-sla.md)
5. [PostgreSQL for the tests: Testcontainers with an embedded fallback](docs/adr/0005-postgres-in-tests.md)

## 5. Stack and exact versions

| Component | Version |
| --- | --- |
| Java (LTS) | Temurin 21.0.13.1+2 |
| Spring Boot | 3.5.16 (Spring MVC, Spring Security 6.5, Spring Data JPA, Hibernate 6.6.53) |
| PostgreSQL | 16 (`postgres:16-alpine` in compose and CI, embedded 16.16 in the tests) |
| Flyway | 11.7.2 (`flyway-core` + `flyway-database-postgresql`) |
| Thymeleaf | 3.1.5 with `thymeleaf-extras-springsecurity6` |
| Bootstrap | 5.3.3 (vendored in `src/main/resources/static/css`, no CDN at runtime) |
| BouncyCastle | 1.87 (required by Spring Security's Argon2id) |
| Maven | 3.9.9 through the Maven Wrapper (`./mvnw`) |
| Tests | JUnit 5.12.2, MockMvc, Testcontainers 1.21.4, embedded-postgres 2.2.3 |

Versions are pinned in `pom.xml` (Spring Boot parent, explicit BouncyCastle and embedded-postgres versions) and
in `.mvn/wrapper/maven-wrapper.properties`; there is no floating version anywhere.

## 6. Quick start and sample data

### Option A: Docker Compose (one command)

```bash
cp .env.example .env          # optional, the defaults work
docker compose up --build
```

Then open http://localhost:8080 and sign in with one of the demo accounts above. Flyway migrates the schema,
the demo seeder creates accounts, team memberships and eight synthetic tickets.

### Option B: Local run

Requirements: JDK 21 and a PostgreSQL 16 instance.

```bash
createdb ticketdesk
export DB_URL=jdbc:postgresql://localhost:5432/ticketdesk
export DB_USER=your-user DB_PASSWORD=your-password
./mvnw spring-boot:run
```

Configuration is environment-based (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `SERVER_PORT`, `COOKIE_SECURE`,
`DEMO_SEED`, `DEMO_PASSWORD`, `ATTACHMENT_DIR`); see `.env.example`. Set `DEMO_SEED=false` to start with an empty database.

## 7. Tests and CI

```bash
./mvnw verify        # unit tests + integration tests against a real PostgreSQL
```

The integration tests need a PostgreSQL server. When a Docker daemon is reachable they use Testcontainers
(`postgres:16-alpine`); otherwise they start the same PostgreSQL binaries through embedded-postgres. Each test
class gets a fresh database, so Flyway always migrates a clean schema.

Actual result of the last run on this machine (embedded PostgreSQL 16.16, JDK 21.0.13.1):

```
[INFO] Tests run: 37, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

| Acceptance test | Covers | Tests |
| --- | --- | --- |
| TD-A1 | Requester A cannot read requester B's ticket or internal notes | 2 |
| TD-A2 | Two agents claim the same ticket concurrently: exactly one succeeds | 2 |
| TD-A3 | Invalid transition or stale version rejected, no partial audit entry | 3 |
| TD-A4 | SLA deadlines and overdue report follow the injected clock; reopen policy | 2 |
| TD-A5 | Missing CSRF token rejected; disabled account cannot access | 5 |
| TD-A6 | Clean migration + seed + login + ticket resolution | 3 |
| TD-A7 | Attachments: upload, download, foreign access hidden, executable refused, path in the file name neutralised, 10 MB and 5-file limits | 6 |
| Unit | Transition policy, SLA policy, CSV sanitising | 11 |

Details, per-test names and the run log are in [`docs/test-report.md`](docs/test-report.md).

CI: [`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs `./mvnw -B verify` on JDK 21 with a read-only
token, pinned action versions and the Maven cache keyed by `pom.xml`. Dependabot watches Maven, GitHub Actions
and Docker.

## 8. Security and privacy

- Session login through Spring Security with CSRF tokens on every mutating request, session fixation
  protection and cookies marked HttpOnly, SameSite=Lax and (under HTTPS) Secure.
- Argon2id password hashing with the OWASP baseline parameters (19 MiB, 2 iterations, 1 thread).
- Deny by default: `/admin/**` requires the admin role, `/agent/**` the agent role, everything else needs a
  session. Authorization for a single ticket is decided in the service: requesters see their own tickets,
  agents the tickets of their teams, administrators everything. A hidden ticket answers 404, not 403.
- An existing session is re-checked on every request, so disabling an account or changing a role takes effect
  immediately instead of at session expiry.
- All writes are validated on the server and bounded in length; comments are rendered as text.
- Claims use an atomic conditional UPDATE; status changes use `@Version` optimistic locking and write the audit
  entry in the same transaction.
- The CSV export is admin-only and neutralises formula-leading values.
- Attachments are accepted only when their own bytes match the allowlist (PNG, JPEG, GIF, WebP, PDF, plain text,
  CSV, ZIP), so a renamed executable or an HTML page is refused; the browser's content type is never stored or
  served. Bytes are written outside the web root under a generated name, the display name is reduced to its last
  path segment, downloads are served with `X-Content-Type-Options: nosniff` and the same 404 rule as the ticket.
- No secrets in the repository: configuration comes from the environment, `.env` is ignored, and the demo
  password is a published synthetic credential that must be changed for any real use.

Threat model, trust boundaries and known weaknesses: [`docs/threat-model.md`](docs/threat-model.md).

## 9. Known limitations and roadmap

- No e-mail notification when a ticket is created or resolved.
- One support team per ticket, chosen by configuration (`ticketdesk.tickets.default-team`), not per category.
  Administrators can reassign within the team, which is what the specification asks for.
- SLA budgets are calendar hours; business hours, holidays and time zones per team are not modelled.
- Pagination and reports are efficient at demo scale; a very large ticket table would need tuned indexes and
  probably a materialised reporting view.
- Attachments are stored on the local disk of the instance and are not virus-scanned; a multi-instance
  deployment would need shared storage (object storage) instead of a local directory.
- No REST API, so no OpenAPI document.
- Single instance: the session lives in memory, so a second instance would need sticky sessions or a shared
  session store.
- No public hosted instance. `docker compose up --build` is the supported way to run it.

Roadmap: e-mail notifications, category to team routing, a REST API with OpenAPI, a shared session store for
horizontal scaling, and a hosted demo behind authentication.

## 10. License, authorship and credits

MIT License, see [LICENSE](LICENSE). Copyright 2026 Adel Mohamed Eid.

Authorship: the project was built for this portfolio as an AI-assisted implementation. The specification comes
from the portfolio blueprint (requirements, design, delivery and definition of done); the implementation,
tests and documentation in this repository were written with an AI coding agent working under the author's
direction, and every commit records that co-authorship in its trailer. Review the code before presenting it as
your own work in an interview: [`docs/demo.md`](docs/demo.md) lists the flows you should be able to explain and
reproduce.

Credits: Spring Boot, Spring Security, Spring Data JPA, Flyway, Thymeleaf, Bootstrap, PostgreSQL, Testcontainers
and embedded-postgres, all under their respective open-source licenses.

German summary: [README.de.md](README.de.md).
