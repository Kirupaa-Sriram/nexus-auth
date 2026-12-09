# NexusAuth

![CI](https://github.com/Kirupaa-Sriram/nexus-auth/actions/workflows/ci.yml/badge.svg)

A centralized **authentication and single sign-on platform** built with Spring Authorization Server, plus a **Notes service** that
acts as both an OAuth2 client and a resource server. Notes support tags, full-text-style search and file attachments stored in
S3-compatible object storage, and the whole stack ships with Prometheus and Grafana monitoring.

**Stack:** Java 17 · Spring Boot 3.3 · Spring Security 6 · Spring Authorization Server · OAuth2 / OIDC · JWT (RS256) · PostgreSQL 16 ·
Flyway · AWS SDK v2 (S3) · LocalStack · Micrometer · Prometheus · Grafana · Docker Compose · Maven multi-module

## Architecture

```mermaid
flowchart LR
  U["Browser / API client"]
  subgraph Compose["Docker Compose network"]
    A["auth-server :9000<br/>Authorization Server, login, first-party API"]
    N["notes-service :8081<br/>OAuth2 client + resource server"]
    PG[("PostgreSQL<br/>nexus_auth | nexus_notes")]
    S3[("S3 bucket<br/>LocalStack in dev, AWS S3 in prod")]
    P["Prometheus"]
    G["Grafana"]
  end
  GO["Google OIDC"]

  U -->|"1 open Notes"| N
  N -->|"2 redirect: authorization code flow"| A
  U -->|"3 login: password or Google"| A
  A <-->|"federated login"| GO
  A -->|"4 code, then JWT access + ID token"| N
  U -->|"5 API call with Bearer JWT"| N
  N -.->|"JWKS public keys, no DB call"| A
  A --- PG
  N --- PG
  N -->|"attachment bytes"| S3
  P -->|"scrape /actuator/prometheus"| A
  P -->|"scrape /actuator/prometheus"| N
  G --> P
```

| Module | Responsibility |
|---|---|
| `auth-server` | Spring Authorization Server (OAuth2 + OIDC, JWKS, consent), first-party register/login/refresh/logout API, Google login, RBAC, audit log |
| `notes-service` | Notes CRUD, tags, search, attachments. Validates JWTs from the auth server; no shared secret, no DB call to the auth server |
| `nexus-common` | Shared RFC 7807 error handling, JWT-to-authority converter, request-id filter, OpenAPI config, JSON logging |

## Features

**Security**
- Authorization Code flow with PKCE for public clients, OIDC discovery, JWKS and UserInfo endpoints
- RS256-signed JWTs; one RSA key signs both OAuth2 tokens and first-party login tokens
- Refresh tokens: random 256-bit values, stored only as SHA-256 hashes, **rotated on every use**, grouped in families;
  replaying a used token revokes the whole family and raises an audit event
- RBAC (`ROLE_USER`, `ROLE_ADMIN`) with method security, plus **scopes** (`notes.read`, `notes.write`) enforced by the Notes API
- Google login with a safe account-linking policy (links only on verified email, defends against pre-hijacking)
- Per-user data isolation: other users' notes return `404`, never `403`
- Audit log of security events, ProblemDetail error responses, no stack traces or internals in prod

**Notes service**
- CRUD with validation, tags (normalised, max 10), owner-scoped search by text and tag with pagination
  (trigram GIN indexes keep `LIKE '%x%'` fast)
- Attachments: upload / list / download / delete. Bytes in S3, metadata (name, type, size, SHA-256) in PostgreSQL.
  Type allow-list **plus** magic-byte check, 5 MB limit, 10 per note, `nosniff` and `no-store` on downloads

**Operations**
- Flyway migrations for both databases, `ddl-auto: validate`
- Docker Compose: prod-profile stack, dev override (LocalStack), optional monitoring stack
- Actuator on a separate management port that is never published to the host
- Micrometer metrics: HTTP latency/errors, JVM, connection pool, plus business metrics
  (`nexus_auth_login_total`, `nexus_auth_refresh_reuse_detected_total`, `notes_attachments_uploaded_total`)
- Provisioned Grafana dashboard
- Secrets are Docker secret files, never in YAML or Git. Swagger is **off by default** and only enabled by the `dev` profile
- The prod profile refuses to start without a real RSA key

## Quick start

Requirements: Docker, and Git Bash / WSL / macOS / Linux for the helper scripts.

```bash
git clone https://github.com/Kirupaa-Sriram/nexus-auth.git && cd nexus-auth
bash scripts/init-secrets.sh          # creates ./secrets (git-ignored); prints the bootstrap admin password

# Dev: Swagger on + LocalStack S3
docker compose -f docker-compose.yml -f docker-compose.dev.yml up --build

# Dev + monitoring
docker compose -f docker-compose.yml -f docker-compose.dev.yml -f docker-compose.monitoring.yml up --build
```

| URL | What |
|---|---|
| http://localhost:9000/swagger-ui.html | Auth API docs (dev profile only) |
| http://localhost:8081/swagger-ui.html | Notes API docs (dev profile only) |
| http://localhost:8081 | Notes: triggers SSO login through the auth server |
| http://localhost:9000/.well-known/openid-configuration | OIDC discovery |
| http://localhost:9090 / http://localhost:3000 | Prometheus / Grafana (monitoring stack; user `admin`, password in `secrets/grafana_admin_password`) |

> **LocalStack note:** its free image requires an auth token since March 2026. The dev override pins `localstack/localstack:4.14`
> (last token-free release). To use the current image set `LOCALSTACK_IMAGE` and `LOCALSTACK_AUTH_TOKEN` (see `.env.example`).
> The application only uses the S3 API, so MinIO or real S3 work too.

### Try it

```bash
bash scripts/smoke-test.sh      # register, login, CRUD, search, attachments, isolation, refresh rotation + replay
```

Or use [`docs/requests.http`](docs/requests.http) in IntelliJ, or Swagger UI.

## API overview

| Endpoint | Auth | Notes |
|---|---|---|
| `POST /api/auth/register`, `/login`, `/refresh`, `/logout` | public | refresh/logout take the refresh token in the body |
| `POST /api/auth/logout-all` | Bearer | revokes every refresh-token family of the user |
| `GET /api/users/me`, `/api/admin/users/**` | Bearer / `ROLE_ADMIN` | |
| `GET/POST /api/notes`, `GET/PUT/DELETE /api/notes/{id}` | `SCOPE_notes.read` / `SCOPE_notes.write` | |
| `GET /api/notes/search?q=&tag=&page=&size=` | `SCOPE_notes.read` | owner-scoped, newest first, max 50 per page |
| `POST/GET /api/notes/{id}/attachments`, `GET/DELETE .../{attachmentId}` | read / write scope | multipart field name `file` |
| `GET /api/notes/admin/all` | `ROLE_ADMIN` + `SCOPE_notes.read` | |

### Authorization model

`roles` answer **what kind of user this is**; `scopes` answer **what the client holding the token may do**. Notes enforces
scopes plus ownership. Tokens from the OAuth2 flow get scopes from the client registration (and consent); tokens from
`/api/auth/login` get the configured `app.jwt.first-party-scopes`.

## Configuration and secrets

| Secret file (`./secrets`) | Used by |
|---|---|
| `db_password` | PostgreSQL, both services |
| `jwt_private.pem`, `jwt_public.pem` | auth-server (prod refuses to start without them) |
| `notes_client_secret` | auth-server (client registry) and notes-service (must match; auto-reconciled at startup) |
| `google_client_id`, `google_client_secret` | Google login (`disabled` = off) |
| `bootstrap_admin_password` | first admin account |
| `grafana_admin_password` | Grafana (monitoring stack) |

Profiles: `dev` (Swagger, debug logs, ephemeral signing key, LocalStack) and `prod` (JSON logs, key files required, Swagger off).

## Testing

```bash
./mvnw test -Dtest='JwtServiceTest,NexusJwtAuthenticationConverterTest,NoteControllerSecurityTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Database-free tests cover token claims, JWT-to-authority mapping and endpoint authorization (a role-only token is rejected,
a read-only token cannot write). `scripts/smoke-test.sh` covers the full stack.

## Design decisions

- **One signing key, standard validation.** Resource servers verify tokens with the public key from JWKS, so they need no secret and no call to the auth server.
- **Short-lived access tokens (15 min) + rotating refresh tokens.** JWTs cannot be revoked, so the revocable credential is the refresh token.
- **Ports and adapters for storage.** `ObjectStorage` hides the AWS SDK; the same code runs against LocalStack and S3.
- **DB and S3 cannot share a transaction,** so the order of operations is chosen to leave only harmless garbage on failure (see `AttachmentService`).
- **Management port separation.** Metrics and health are reachable by Prometheus on the Docker network, never from the host.

## Known limitations

- No email verification for local registrations; no rate limiting on login
- Single logout across apps is not implemented (logging out of Notes keeps the auth-server session)
- Access tokens carry no `aud` claim; scope separation does that job today
- LocalStack's free S3 has no persistence: after `docker compose down` attachment metadata may point at objects that are gone (`down -v` resets both)
- Integration tests with Testcontainers are the next step

## License

See [LICENSE](LICENSE).
