# Security policy

TicketDesk is a portfolio project with synthetic demo data. It is not operated as a public service.

## Reporting a vulnerability

Please report security issues privately to **adelnomsan@gmail.com** with a short description, the affected
route or class and, if possible, a reproduction. Do not open a public issue for a vulnerability.

Expect an acknowledgement within a few days. Please allow reasonable time for a fix before publishing details.

## Scope

In scope: the application code in this repository (authentication, authorization, ticket workflow, reporting,
audit) and the container and compose configuration.

Out of scope: the demo accounts and the published demo password, and any deployment that reuses the demo
password without changing it.

## What the project already does

- Spring Security form login with session cookies (HttpOnly, SameSite=Lax, Secure under HTTPS), CSRF tokens
  on every mutating request and session fixation protection.
- Argon2id password hashing with the OWASP baseline parameters.
- Deny-by-default routing and authorization checks inside the service layer, not in templates.
- Input validation and length bounds on every form; comments are rendered as text, never as HTML.
- An audit trail written inside the same transaction as the state change it records.
- CSV export restricted to administrators, with spreadsheet formula injection neutralised.
