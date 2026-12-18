# ADR 0002: Session authentication with Argon2id instead of JWT

- Status: accepted
- Date: 2026-12-18

## Context

The specification asks for Spring Security session authentication, strong password hashing, session fixation
protection, Secure/HttpOnly/SameSite cookies and CSRF tokens, and rules out a custom JWT implementation. The
application is server-rendered and single-instance.

## Decision

Spring Security form login with an HTTP session, `Argon2PasswordEncoder` with the OWASP baseline parameters
(19 MiB memory, 2 iterations, 1 thread, 16-byte salt, 32-byte hash; BouncyCastle provides the implementation),
`changeSessionId()` on authentication, CSRF on every mutating request, and an `AccountStatusFilter` that
re-checks the account behind an existing session on each request.

## Consequences

- No token storage in the browser and no refresh-token logic; logout invalidates the session on the server.
- Sessions live in memory, so a second instance needs sticky sessions or a shared session store. That limitation
  is documented instead of hidden.
- Argon2id needs roughly 19 MiB per hash operation; the login endpoint is the only place that pays it.
- The re-check on each request costs one indexed query and makes disabling an account take effect immediately,
  which is worth more than the saved query for this application.
