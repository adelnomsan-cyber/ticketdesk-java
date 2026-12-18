# ADR 0003: Atomic conditional UPDATE for claiming, optimistic locking for everything else

- Status: accepted
- Date: 2026-12-18

## Context

Two agents may press "Claim" on the same open ticket within milliseconds. The specification requires exactly one
winner and a clean conflict for the other. Status changes have the same problem in a milder form: two tabs of the
same agent could submit an outdated version.

## Decision

- Claim: one JPQL bulk update guarded by the current status, in a single transaction:
  `UPDATE Ticket t SET status = IN_PROGRESS, assignedTo = :agent, version = version + 1 WHERE id = :id AND status = OPEN`.
  Zero updated rows means the ticket was taken; the service answers 409 and writes no audit entry.
- Everything else: `@Version` optimistic locking on the ticket, plus the version submitted with the form is
  compared before the policy runs, so a stale browser tab is rejected with 409 instead of silently overwriting.
- The audit entry is written inside the same transaction as the change.

## Consequences

- The claim needs no lock table, no queue and no retry loop: the database row lock serialises the two updates.
- The winning thread sees the fresh version, because the bulk update clears the persistence context.
- Every write path that bypasses JPA must bump `version` itself (only the claim does, and it does so explicitly).
- A rejected claim leaves no trace in the audit trail, which is what "no partial audit entry" means.
