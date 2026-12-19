# Test report

## How to reproduce

```bash
./mvnw verify
```

The integration tests start a real PostgreSQL: Testcontainers (`postgres:16-alpine`) when a Docker daemon is
reachable, otherwise embedded-postgres with PostgreSQL 16.16 binaries. Every test class gets a fresh database, so
Flyway migrates an empty schema each time and the demo seeder runs from scratch.

## Last run

Environment: JDK 21.0.13.1 (Temurin), Maven 3.9.9, embedded PostgreSQL 16.16, Linux x86_64, 1 vCPU.

```
[INFO] Tests run: 37, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

| Test class | Tests | Result | Time |
| --- | --- | --- | --- |
| `TicketPolicyTest` (unit) | 7 | pass | 0.3 s |
| `SlaPolicyTest` (unit) | 2 | pass | 0.03 s |
| `CsvSanitizerTest` (unit) | 2 | pass | 0.01 s |
| `AttachmentTypesTest` (unit) | 3 | pass | 0.01 s |
| `AcceptanceA1AuthorizationTest` | 2 | pass | 1.9 s |
| `AcceptanceA2ConcurrentClaimTest` | 2 | pass | 2.5 s |
| `AcceptanceA3TransitionRulesTest` | 3 | pass | 2.1 s |
| `AcceptanceA4SlaAndReopenTest` | 2 | pass | 11.6 s |
| `AcceptanceA5SecurityTest` | 5 | pass | 2.1 s |
| `AcceptanceA6EndToEndTest` | 3 | pass | 1.8 s |
| `AttachmentAcceptanceTest` | 6 | pass | 2.6 s |
| **Total** | **37** | **pass** | **31.9 s** |

## What each acceptance test proves

| ID | Test method | Assertion |
| --- | --- | --- |
| TD-A1 | `requesterIsolation` | requester1 reads their own ticket and sees the public comment; the internal note text does not appear in the rendered page; requester2's ticket answers 404 for both GET and POST; the ticket list does not contain the foreign reference |
| TD-A1 | `agentOutsideTeamSeesNothing` | an agent without membership in the ticket team gets 404 |
| TD-A2 | `concurrentClaims` | two threads claim the same ticket at the same barrier: exactly one succeeds, the loser gets a conflict, the ticket ends IN_PROGRESS with one assignee, `version = 1`, and exactly one `TICKET_CLAIMED` audit entry exists |
| TD-A2 | `secondClaimThroughHttp` | a second claim over the web UI answers 409 and leaves the first assignee untouched |
| TD-A3 | `invalidTransitionLeavesNoAuditTrail` | `OPEN -> CLOSED` answers 409, the ticket stays OPEN and the audit table does not grow |
| TD-A3 | `staleVersionIsRejected` | a transition with an outdated version answers 409, the status and the version stay unchanged, no audit entry is written |
| TD-A3 | `requesterCannotResolve` | a requester cannot resolve an in-progress ticket through the endpoint (409) |
| TD-A4 | `slaFollowsInjectedClock` | a P1 ticket created at a fixed instant is due exactly four hours later; after advancing the clock five hours the report counts one overdue ticket; after resolving, the median resolution time for P1 is 300 minutes |
| TD-A4 | `reopenPolicy` | reopen after six days is accepted and resets the deadline to 24 hours for P2; a second resolution followed by eight days is rejected with the reopen-window message |
| TD-A5 | `missingCsrfTokenIsRejected` | a POST without a CSRF token answers 403 and creates no ticket |
| TD-A5 | `anonymousIsRedirected` | an anonymous request is redirected to the login page |
| TD-A5 | `disabledAccountLosesAccess` | after the admin disables the account, the open session is redirected to `/login?disabled` and a fresh login is rejected |
| TD-A5 | `requesterCannotReachAdmin` | a requester gets 403 on `/admin/reports` and `/admin/audit` |
| TD-A5 | `requesterCannotCreateInternalNote` | a forged `visibility=INTERNAL` from a requester is stored as PUBLIC |
| TD-A6 | `migrationsAndSeedAccounts` | Flyway reports three applied migrations (current version 3), the demo accounts, five categories and two teams exist |
| TD-A6 | `demoSeedCreatesTickets` | the seeder creates at least seven tickets, three comments and ten audit entries |
| TD-A6 | `createClaimResolve` | requester creates a ticket over HTTP, agent claims and resolves it, the requester sees "Resolved" and the public resolution comment, the audit trail holds exactly one created, one claimed and one status-change entry, and the admin pages (report, CSV, audit) render |

| TD-A7 | `uploadAndDownload` | a requester attaches a PNG: the row stores the sniffed type and the byte size, the page lists the file, the download answers 200 with `image/png`, `X-Content-Type-Options: nosniff` and the exact bytes, and an anonymous download is redirected to the login |
| TD-A7 | `foreignTicketIsHidden` | a second requester gets 404 for the download and for an upload on a foreign ticket |
| TD-A7 | `agentAccess` | an agent of the ticket team downloads the file; a text file is served as `text/plain` with `Content-Disposition: attachment` |
| TD-A7 | `hostileUploads` | an executable (`MZ`) renamed to `.png` is refused with a readable message and nothing is stored; a name of `../../etc/passwd` is stored as `passwd` |
| TD-A7 | `limits` | the sixth attachment and a file over 10 MB are refused with a readable message and leave the stored set unchanged |
| TD-A7 | `csrfRequired` | an upload without a CSRF token answers 403 |

## Negative cases and failure behaviour

- Rejected transitions and stale versions never write audit rows (asserted by counting before and after).
- The concurrent claim is a real race: two threads, a `CyclicBarrier`, separate transactions.
- A missing CSRF token is rejected by the framework before the controller runs.
- Uploads are rejected before anything is written to disk: the ticket check runs first, then the size, the count
  and the byte signature, and only then is the file stored.
- Hidden resources answer 404 rather than 403, so the existence of a foreign ticket is not disclosed.

## What is not covered

- No browser-level end-to-end test (the screenshots in `screenshots/` were taken from the running application,
  but no Playwright/Selenium suite is part of the build).
- No load or performance test.
- Uploaded files are not scanned for malware; only the byte signature and the size are checked.
- No test for the Docker image build inside CI; the workflow runs the Maven build and the test suite.
