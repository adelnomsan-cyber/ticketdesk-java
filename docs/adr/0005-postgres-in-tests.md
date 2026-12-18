# ADR 0005: PostgreSQL for the tests, with a no-Docker fallback

- Status: accepted
- Date: 2026-12-18

## Context

The integration tests must run against a real PostgreSQL, because the application relies on `timestamptz`, a
database sequence, a conditional bulk update and Flyway migrations. An in-memory database would test a different
product. The specification names Testcontainers, which needs a Docker daemon. The machine this project was built
and verified on has no Docker.

## Decision

`PostgresTestServer` starts one PostgreSQL per test JVM and creates a fresh database per test class:

1. If `DockerClientFactory.instance().isDockerAvailable()`, start `postgres:16-alpine` with Testcontainers. This is
   the path used by GitHub Actions.
2. Otherwise start the same PostgreSQL version through `io.zonky.test:embedded-postgres` with the
   `embedded-postgres-binaries-bom` pinned to 16.16.

Both paths give the same server version, the same Flyway migrations and the same SQL dialect. A test class declares
its database with one line: `TestDatabase.register(registry, MyTest.class)`.

## Consequences

- `./mvnw verify` runs the full suite with and without Docker; no test is skipped and no test is disabled.
- The fallback downloads a PostgreSQL binary archive on first use (from Maven Central), so the first run needs
  network access.
- Two code paths in the test support need to keep working. The interface is deliberately small: a JDBC URL, a user,
  a password and a `create database` statement.
- The test report states which backend was used, so a reader can tell where the evidence came from.
