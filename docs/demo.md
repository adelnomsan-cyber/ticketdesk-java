# Demo walkthrough

Run the application (`docker compose up --build`, or `./mvnw spring-boot:run` against a local PostgreSQL), open
http://localhost:8080 and follow the five steps below. The screenshots in `screenshots/` show the same steps.

## 1. Sign in as a requester

`requester1@ticketdesk.local` / `TicketDesk#2026` (see `.env.example` for `DEMO_PASSWORD`).
The landing page is the requester dashboard with open, resolved and closed counts and the recent tickets.

## 2. Create a ticket

**New ticket** → title, description, category, priority. The reference (`TD-0010xx`), the creation time and the
SLA deadline are generated on the server; the deadline follows the priority (P1 4 h, P2 24 h, P3 72 h, P4 168 h).
The ticket opens in the requester view: description, timeline, and only public comments.

## 2b. Attach a file to the ticket

Still as the requester: on the ticket page, **Attachments** -> *Choose file* -> **Attach file**. A screenshot, a log
file, a PDF or a ZIP is accepted (10 MB, five files per ticket); anything else is refused with a message, because
the server looks at the bytes instead of trusting the file extension. The file appears in the list with its size,
the uploader and the time, and the upload is recorded in the audit trail.

## 3. Claim and resolve as an agent

Sign out, sign in as `agent1@ticketdesk.local`. The queue lists the tickets of the support team with status,
priority and due date; overdue tickets are marked in red. Open a ticket, press **Claim this ticket**, then
**Mark resolved**. Add a comment and switch visibility: *Internal note* is only visible to the support team, and
the requester never sees it.

Claiming is a single conditional database update. If two agents press the button at the same moment, one gets the
ticket and the other gets a conflict page; the ticket is never assigned twice.

## 4. Confirm the resolution as the requester

Sign back in as the requester. The ticket shows status *Resolved*, the resolution comment, and the buttons
**Close ticket** and **Reopen ticket**. Reopening is possible within seven days of the resolution; it resets the
deadline using the current priority and is recorded in the audit trail.

## 5. Look at the administration

Sign in as `admin@ticketdesk.local`:

- **SLA report**: open and overdue counts, and median resolution time per priority, computed against the server
  clock in UTC. **Export CSV** downloads the same numbers.
- **Accounts**: create an account, change a role, disable an account. Disabling takes effect immediately, even for
  an open session.
- **Categories**: add a category or deactivate one; only active categories can be chosen on the ticket form.
- **Audit**: assignment, status and role changes, filterable by action. Comment bodies and password hashes never
  appear there.

## Flows to be able to explain in an interview

1. Why the ticket detail answers 404 instead of 403 for a foreign ticket, and where that decision is made.
2. How the concurrent claim works: the conditional `UPDATE`, the row lock, why the loser gets a conflict and why
   the audit entry cannot be duplicated.
3. Why the status rules live in a pure class and how the injected `Clock` makes the SLA tests deterministic.
4. Why the audit entry is written in the same transaction as the change, and what would break otherwise.
5. How CSRF protection, the session cookie flags and the re-check of the account on every request work together.
6. How an upload is checked: why the content type from the browser is not trusted, what the allowlist looks at,
   why the file name on disk is generated, and why the download runs the ticket check again.
7. What the project deliberately does not do (business-hour SLA, e-mail notifications, REST API, multi-instance
   sessions, virus scanning).
