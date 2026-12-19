# Architecture

## Request flow

```mermaid
flowchart LR
    B[Browser<br/>Thymeleaf pages] -->|HTTPS, session cookie, CSRF| S[Spring Security<br/>filter chain]
    S --> C[Spring MVC controller<br/>tickets, users, reports, audit]
    C --> P[Service layer<br/>TicketService, UserService, ReportService]
    P --> R[TicketPolicy / SlaPolicy<br/>pure rules, clock as parameter]
    P --> J[Spring Data JPA<br/>repositories]
    J --> D[(PostgreSQL 16)]
    P --> A[AuditService<br/>same transaction]
    A --> D
    F[Flyway] --> D
```

The web layer only translates HTTP to a service call. Every authorization decision and every state change
happens in the service layer, so a new controller cannot bypass a rule. `TicketPolicy` and `SlaPolicy` contain
no Spring, no persistence and no clock of their own: they are pure functions over values the service passes in,
which is why the workflow rules are covered by plain JUnit tests.

## Packages (package by feature)

| Package | Contents |
| --- | --- |
| `auth` | `AppUserDetails`, `AppUserDetailsService`, `AccountStatusFilter`, login and landing controller |
| `users` | `User`, `Team`, `Membership`, `Role`, repositories, `UserService`, admin account controller |
| `tickets` | `Ticket`, `Comment`, `Attachment`, `Category`, `Priority`, `TicketStatus`, `TicketPolicy`, `SlaPolicy`, `TicketService`, `AttachmentService`, `AttachmentStore`, `AttachmentTypes`, ticket and attachment controllers |
| `audit` | `AuditEvent`, `AuditAction`, `AuditService`, audit view |
| `reports` | `ReportService` (SLA metrics), CSV sanitiser, report controller |
| `demo` | `DemoDataSeeder` (synthetic accounts, tickets, comments, audit entries) |
| `common` | exceptions, the `@ControllerAdvice` that maps them to HTTP status codes, formatting helper |
| `config` | `SecurityConfig`, `ClockConfig` |

Inside a feature the layers stay separate: web DTOs and forms in `*.web`, service and commands in `*.service`,
persistence in `*.persistence`, domain types in `*.domain`, pure rules in `*.policy`.

## Data model (tables)

| Table | Purpose | Constraints and indexes |
| --- | --- | --- |
| `users` | accounts with role and active flag | `email` unique (normalised to lower case), `password_hash` never logged or exported |
| `teams`, `team_members` | support teams and their agents | unique `(team_id, user_id)` |
| `categories` | request categories | `name` unique, `active` flag instead of deletion |
| `tickets` | the request itself | `ref` unique from the sequence `ticket_ref_seq`, `version` for optimistic locking, indexes `(team_id, status, due_at)`, `(requester_id, created_at desc)`, `(assigned_to)` |
| `comments` | public comments and internal notes | `visibility` = PUBLIC or INTERNAL, index `(ticket_id, created_at)` |
| `audit_events` | append-only trail | short state labels only, index `(created_at desc)` and `(ticket_id, created_at)` |
| `ticket_attachments` | files on a ticket | `storage_key` unique (the name on disk, never the display name), `byte_size > 0`, index `(ticket_id, created_at)`; the row goes with the ticket |

List queries fetch requester, team, category and assignee in the same query, so the ticket list does not produce
an N+1 pattern.

## Write paths

| Action | Transaction | Protection |
| --- | --- | --- |
| Create ticket | insert ticket + audit entry | server-side validation, reference from a database sequence |
| Claim ticket | conditional `UPDATE ... WHERE status = OPEN` + audit entry | row lock; a second claim updates zero rows and answers 409 |
| Change status | load, policy decision, version check, update + audit entry | `@Version` optimistic locking plus the version submitted with the form |
| Comment | insert comment + audit entry | visibility forced to PUBLIC for requesters |
| Attach a file | check the bytes against the allowlist, write the file, insert the row + audit entry | the ticket is checked first (404 for a foreign one), 10 MB and 5 files per ticket, the browser's file name is reduced to its last path segment |
| Admin change | update user or category + audit entry | role check in the service, no self-disable, no self-demotion |

## Runtime and operations

`application.yml` reads its configuration from the environment (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `DEMO_SEED`,
`COOKIE_SECURE`, ...). Flyway owns the schema (`src/main/resources/db/migration`); Hibernate runs with
`ddl-auto: validate`, so a mismatch between entity and migration fails the start instead of drifting silently.
`/actuator/health` is the health endpoint used by the compose healthcheck and by CI.
