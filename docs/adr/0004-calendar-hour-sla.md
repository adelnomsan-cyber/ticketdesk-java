# ADR 0004: Calendar-hour SLA with an injected clock

- Status: accepted
- Date: 2026-12-18

## Context

The specification defines the MVP SLA as calendar hours (P1 4 h, P2 24 h, P3 72 h, P4 168 h) and explicitly
excludes business-hour logic. Deadlines must be reported in UTC and the overdue report must agree with them.

## Decision

- `SlaPolicy` computes `due_at = created_at + priority budget` and answers the overdue question as a pure
  function of `due_at`, `status` and the current instant.
- The application never calls `Instant.now()`. A `Clock` bean is injected into the services, the seeder and the
  formatting helper; production uses `Clock.systemUTC()`, tests replace it with a mutable clock.
- On reopen the deadline is recomputed from the reopen instant and the current priority.

## Consequences

- The SLA tests are deterministic: a fixed clock proves the four-hour deadline, the five-hour overdue state and a
  300-minute median resolution time exactly.
- Calendar hours mean a P1 ticket opened on Friday evening is overdue on Saturday morning. That is what the
  specification asks for; business hours would need a calendar table and a holiday source.
- Because the clock is a bean, the seeded demo data is reproducible relative to a fixed instant in tests.
