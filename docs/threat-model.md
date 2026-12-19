# Threat model

## Assets

Ticket contents (including internal notes and attachments), account data (password hashes), the audit trail, and
the integrity of the workflow state (who owns a ticket, which status it is in).

## Trust boundaries

| Boundary | What crosses it | Assumption |
| --- | --- | --- |
| Browser → application | session cookie, CSRF token, form data | the browser is untrusted; every field can be forged |
| Application → PostgreSQL | SQL with bound parameters | the database is trusted, the network between app and DB is private |
| Administrator → configuration | environment variables, demo seeding | operators are trusted, the demo password is public by design |

## Threats and mitigations

| Threat | Mitigation | Where |
| --- | --- | --- |
| Reading a foreign ticket or an internal note by guessing a URL | authorization in the service on every read; hidden tickets answer 404; internal notes filtered by query for requesters | `TicketService.loadVisible`, `TicketService.detail` |
| Forging requester, role or assignment in the request | role and owner come from the authenticated principal, never from a form field | `TicketService`, `TicketController` |
| Cross-site request forgery on a mutation | Spring Security CSRF tokens on all non-GET requests, SameSite=Lax cookies | `SecurityConfig` |
| Two agents overwriting each other's claim | conditional UPDATE guarded by the current status, 409 for the loser | `TicketRepository.claimOpenTicket` |
| Lost update on status change | `@Version` optimistic locking plus the version submitted with the form | `Ticket`, `TicketService.transition` |
| Partial audit trail after a rejected change | the audit entry is written in the same transaction; a rejection rolls both back | `AuditService` (`Propagation.MANDATORY`) |
| Stored XSS through a comment or ticket text | Thymeleaf escapes by default (`th:text`), no `th:utext` anywhere, CSP without inline script | templates, `SecurityConfig` |
| Session fixation | `changeSessionId()` on authentication | `SecurityConfig` |
| Access after disabling an account | `AccountStatusFilter` re-checks the account on every request and drops the session | `auth/AccountStatusFilter` |
| Offline password cracking after a database leak | Argon2id with 19 MiB, 2 iterations, 1 thread, 16-byte salt | `SecurityConfig.passwordEncoder` |
| Formula injection through the CSV export | leading `= + - @ tab CR` are prefixed with `'`, values quoted | `CsvSanitizer` |
| Reading a foreign attachment by guessing its id | the download runs the same ticket check first; a foreign or unknown attachment answers 404 | `AttachmentService.download`, `TicketService.requireVisible` |
| Uploading an executable or a script disguised as an image | the allowlist is decided from the file's own bytes; the browser's content type is never stored or served; bytes live outside the web root under a generated name; downloads carry `X-Content-Type-Options: nosniff`, and everything that is not an image is served as a download | `AttachmentTypes`, `AttachmentStore`, `AttachmentController` |
| Path traversal through the uploaded file name | only the last path segment is kept, control characters are stripped, the name on disk is a generated key and never derived from the input | `AttachmentService.safeFilename`, `AttachmentStore` |
| Filling the disk with uploads | 10 MB per file, 5 files per ticket, rejected before anything is written | `AttachmentTypes`, `AttachmentService.upload` |
| Information leakage through error pages | one generic error page, no stack traces, no SQL | `GlobalExceptionHandler`, `server.error.whitelabel.enabled=false` |
| Secrets in the repository or in logs | configuration from the environment, `.env` ignored, no password hash or internal note in audit values or exports | `.gitignore`, `AuditService`, `ReportService` |

## Known weaknesses (accepted for the MVP)

- Sessions live in the application memory and are not shared between instances.
- There is no rate limiting or account lockout on the login form; a real deployment should add both at the edge.
- Uploaded files are not virus-scanned. The allowlist and the storage outside the web root lower the risk, but an
  anti-virus step belongs in front of the store in a real deployment.
- The demo password is published. Any deployment must set `DEMO_PASSWORD` and should set `DEMO_SEED=false`.
- The application trusts `X-Forwarded-*` headers (`forward-headers-strategy: framework`), so it belongs behind a
  proxy that sets them and must not be exposed directly.
- No dependency or container scanning runs on a schedule; Dependabot proposes updates, but a real project would
  also add a scanner and triage its findings instead of claiming a clean report.
