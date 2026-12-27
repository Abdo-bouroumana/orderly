# Orderly: architecture notes

How the application is built and why. For running and deploying it, see [README.md](README.md).

## 1. The big picture

```
                      ┌───────────────────────── one server, Docker Compose ─────────────────────────┐
                      │   network "web"                                    network "data"            │
 browser ──HTTPS 443──┼─▶ Caddy ──▶ frontend (Nginx :8080) ──/api/──▶ backend (Spring :8080) ──▶ PostgreSQL │
         ──HTTP 80 ───┼─▶ (redirect to HTTPS, Let's Encrypt challenge)            │                      │
                      └───────────────────────────────────────────────────────────┼──────────────────────┘
                                                                     SMTP 587 + STARTTLS ▼
                                                                        Resend ──▶ recipients' mailboxes
```

- **One origin.** The browser only ever talks to `https://orderly.bouroumana.dev`. Nginx serves the Angular files
  and forwards `/api/` to the backend, so there is no CORS to configure and cookies are same-site.
- **Two Docker networks.** `web` holds Caddy, the frontend and the backend; `data` holds the backend and
  PostgreSQL. The frontend and Caddy can't reach the database, and only Caddy publishes ports.
- **The same images everywhere.** CI builds one backend and one frontend image per commit. Configuration comes
  from environment variables (`.env` in development, `prod.env` on the server).

## 2. Backend

### Packages: one per subject

| Package | Contents |
|---|---|
| `auth` | Login, JWT (`JwtService`, `JwtAuthenticationFilter`), refresh tokens and sessions, password links (invitation, reset) |
| `user` | Users, the admin user management, `GET /api/me` and password change, `UserPolicy` |
| `order` | Orders: the employee side (`MyOrderService`) and the admin side (`AdminOrderService`), `OrderPolicy` |
| `returnrequest` | Return requests and `ReturnPolicy` (7-day window) |
| `notification` | Bell notifications and the listener that turns business events into notifications and emails |
| `email` | `EmailSender` (SMTP), `EmailDispatcher` (after commit, in the background), email texts |
| `audit` | The audit log (`@Immutable` entity) and its list for admins |
| `dashboard` | Counters and recent orders for the admin home page |
| `common` | Error format (`ProblemDetail` + `code`), pages, safe sorting, text search |
| `config` | Spring Security, OpenAPI |

Inside a subject the flow is always: **controller** (HTTP, validation of the body) → **service** (one transaction,
the use case) → **policy** (may this user do this action on this object, in this state?) → **repository**.
Policies also return the list of allowed actions, which the frontend uses to show only the buttons that will work.

### Errors

Every error is an RFC 9457 `application/problem+json` body built in one place (`common/error/Problems`), with
a stable `code` (for example `FOUNDER_PROTECTED`, `RETURN_ALREADY_ACCEPTED`) and, for invalid fields, an `errors`
list of `{field, message}` that the frontend shows under the right input.

### Business rules worth knowing

- **Order lifecycle:** `PENDING → CONFIRMED → DELIVERED`, and `PENDING`/`CONFIRMED → CANCELLED`. A product has a
  quantity of at least 1; a service has none. The owner may edit while it is pending, and cancel while it is
  pending or confirmed.
- **Four-eyes:** an admin acts on other people's orders only. Their own orders go through "My orders" like
  any employee's, and another admin decides.
- **Returns:** only for a delivered product, within 7 days of delivery; one open request at a time, and none
  after one was accepted.
- **Founder:** user id 1, created by migration `V2`, can't be changed by anyone (not even by themselves through
  the admin screens).

## 3. Security

### Sessions

| Piece | Where it lives | Lifetime | Why |
|---|---|---|---|
| **Access token** (JWT, HS256, claims: user id + role) | In the Angular app's memory only, sent as `Authorization: Bearer …` | 15 min | Not readable by other tabs or after a reload; short-lived if stolen |
| **Refresh token** (256 random bits, Base64URL) | `HttpOnly; Secure; SameSite=Strict; Path=/api/auth` cookie. The database stores only its SHA-256 | Until the session ends, 8 h after login | JavaScript can't read it; sent only to `/api/auth` |

- **Rotation:** every `POST /api/auth/refresh` replaces the refresh token with a new one of the same *family*
  (one family = one login on one device).
- **Theft detection:** an already-used refresh token presented again ends every session of that user, except
  within a 10-second grace period (a quick double reload honestly re-sends the previous cookie).
- **No CSRF token needed:** the API reads the access token from a header, which a forged cross-site request
  can't add, and the only cookie is `SameSite=Strict` and limited to `/api/auth`.
- **Frontend side:** one refresh at a time per tab, plus a Web Lock between tabs, so two tabs never present the
  same refresh token.
- **Passwords:** BCrypt (cost 12), 8 to 64 characters and at most 72 bytes (BCrypt's limit). Login takes the same
  time whether the email exists or not (a dummy hash is checked).
- **Password links** (invitation 72 h, reset 1 h): random tokens, stored as SHA-256, single use. The token is in
  the URL *fragment* (`/set-password#token=…`), which browsers never send to the server or in `Referer` headers.

### Authorization

URL rules in `SecurityConfig` (deny by default): `/api/auth/**` and `/actuator/health` are public,
`/api/admin/**` needs `ADMIN`, the rest of `/api/**` needs a signed-in user. Finer rules (four-eyes, founder,
states) are in the policies.

### Database accounts

| Account | Used by | Rights |
|---|---|---|
| Owner (`POSTGRES_USER`) | Flyway, at startup | Creates and changes the schema |
| App (`DB_APP_USER`) | The running backend | `SELECT/INSERT/UPDATE` on business tables, `DELETE` only on `refresh_tokens`, **only `SELECT/INSERT` on `audit_log`**, `UPDATE` of `read_at` only on `notifications` |

A bug or an SQL injection in the running app can't rewrite history, drop tables or edit notifications.

## 4. Data model (migrations `V1`–`V8`)

`users`, `orders` (owner, creator, status, decision fields), `return_requests`, `password_tokens`,
`refresh_tokens` (families, hashes, expiry), `audit_log` (actor, action, target, JSON details),
`notifications` (recipient, kind, read_at). Emails are stored in lowercase; timestamps are `TIMESTAMPTZ` in UTC.
Flyway runs the migrations at every startup; Hibernate only *validates* the schema (`ddl-auto=validate`).

## 5. Events, notifications and email

```
service (in its transaction) ──publishes──▶ OrderEvents / ReturnEvents / AccountEvents
      NotificationListener (same transaction) ──▶ saves the bell rows
                                             └─▶ publishes EmailRequested
      EmailDispatcher (@TransactionalEventListener AFTER_COMMIT + @Async) ──▶ SMTP
```

- An email is sent **only if the transaction committed**: never about something that was rolled back.
- It's sent **in a background thread**, so the user doesn't wait for the mail server, and a mail failure never
  undoes the action. The cost: a failed email is logged (`Email not sent`, without the body, which may contain a
  link) and not retried. "Resend invitation" covers the important case.
- The bell polls `GET /api/me/notifications/unread-count` every 60 seconds.

## 6. Frontend

Angular 22 with standalone components, signals and signal forms. `core/` holds the session (`AuthStore`), the
HTTP interceptor (adds the token, refreshes once on 401) and the guards; `features/` holds the pages by subject,
like the backend; `my` (employee) and `admin` routes are lazy-loaded. Lists keep filters, sorting and page in the
URL. In production Nginx serves the files with long cache headers for hashed files, a strict
Content-Security-Policy (`default-src 'self'`, no inline scripts, `frame-ancestors 'none'`) and the SPA fallback
to `index.html`.

## 7. Build, test and delivery

- **Images:** multi-stage Dockerfiles. The backend is built with Maven (`pom.xml` is copied and the dependencies
  downloaded before the sources, so that step stays cached while only code changes) and runs on a JRE as a
  non-root user, with the heap capped at 75 % of the container's memory. The frontend is built with Node and
  served by `nginx-unprivileged` on port 8080.
- **Tests:** backend integration tests use Testcontainers (a real PostgreSQL 18), so migrations and the app's
  limited rights are tested too; JaCoCo measures coverage. Frontend tests run on Vitest.
- **CI** (`.github/workflows/ci.yml`): backend and frontend tests on every push and pull request; on `main`,
  images tagged with the commit SHA are pushed to ghcr.io, then the `deploy` job runs `deploy/deploy.sh <sha>` on
  the server over SSH and waits until every container is healthy.

## API reference

All paths start with `/api`. Lists accept `page`, `size` (max 100) and `sort`, and return
`{content, page, size, totalElements, totalPages}`. Errors: see section 2.

### Authentication (`/api/auth`, public)

| Method | Path | What it does |
|---|---|---|
| POST | `/auth/login` | `{email, password}` → `{accessToken, …}` + refresh cookie |
| POST | `/auth/refresh` | Refresh cookie → new access token + new cookie (rotation) |
| POST | `/auth/logout` | Ends the whole session (the token family) and clears the cookie |
| POST | `/auth/forgot-password` | `{email}` → always 202, whether or not the account exists; emails a reset link if it does |
| POST | `/auth/token/check` | `{token}` → what the link is for (invitation or reset) and who it's for |
| POST | `/auth/set-password` | `{token, newPassword}` → sets the password, activates an invited account |

### Signed-in user (`/api/me`)

| Method | Path | What it does |
|---|---|---|
| GET | `/me` | The current user's profile (role, founder flag) |
| PUT | `/me/password` | `{currentPassword, newPassword}` |
| GET, POST | `/me/orders` | My orders (filters: title, type, status) / create `{title, type, quantity, comment}` |
| GET, PUT | `/me/orders/{id}` | Details with allowed actions / edit while pending |
| POST | `/me/orders/{id}/cancel` | Optional `{reason}` |
| POST | `/me/orders/{id}/return-requests` | `{reason}` → 201 |
| GET | `/me/return-requests` | My return requests (filter: status) |
| POST | `/me/return-requests/{id}/withdraw` | Withdraw a pending request |
| GET | `/me/notifications`, `/me/notifications/unread-count` | Bell contents and counter |
| POST | `/me/notifications/{id}/read`, `/me/notifications/read-all` | Mark as read |

### Administration (`/api/admin`, role `ADMIN`)

| Method | Path | What it does |
|---|---|---|
| GET | `/admin/dashboard` | Counters and recent orders |
| GET, POST | `/admin/users` | List (filters: names, email, role, status, deleted) / invite `{firstName, lastName, email, role}` |
| GET, PUT, DELETE | `/admin/users/{id}` | Details / edit / soft delete |
| POST | `/admin/users/{id}/deactivate`, `/reactivate`, `/restore` | Account state |
| POST | `/admin/users/{id}/resend-invitation`, `/send-password-reset` | New emailed link |
| GET, POST | `/admin/orders` | All orders (filters) / order for an employee `{userId, title, type, quantity, comment}` |
| GET, PUT | `/admin/orders/{id}` | Details / edit |
| POST | `/admin/orders/{id}/confirm`, `/deliver`, `/cancel` | Decisions (cancel takes `{reason}`); never on your own order |
| GET | `/admin/return-requests`, `/admin/return-requests/{id}` | List (filters: status, names, dates) / details |
| POST | `/admin/return-requests/{id}/accept`, `/reject` | Optional `{comment}` |
| GET | `/admin/audit-log` | The audit log |

### Operations

| Method | Path | What it does |
|---|---|---|
| GET | `/actuator/health` | Used by Docker's healthcheck inside the network; not reachable from the internet (Nginx only forwards `/api/`) |
