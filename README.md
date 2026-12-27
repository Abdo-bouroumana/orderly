# Orderly

An internal web application where employees order products or services for their office. Administrators
review the orders, handle return requests and manage the employee accounts.

**Live:** <https://orderly.bouroumana.dev>. Accounts are created by an administrator, so there is no public sign-up.

| Sign in | Administrator: dashboard | Employee: my orders |
|---|---|---|
| ![Sign-in page](screenshots/login.png) | ![Administrator dashboard](screenshots/admin-dashboard.png) | ![Employee's orders](screenshots/user-my-orders.png) |

## Main features

- **Accounts created by admins only**, activated through an emailed invitation link (valid 72 h). Forgotten
  passwords are reset by an emailed link (valid 1 h).
- **Orders** for a product (with a quantity) or a service, following the lifecycle
  *pending → confirmed → delivered*, or *cancelled*. An admin can also order for an employee.
- **Four-eyes principle:** an admin never confirms, delivers or cancels their own orders.
- **Return requests** for delivered products, within 7 days, accepted or rejected by an admin.
- **Notifications** in the bell and by email when an employee's orders or return requests change.
- **Audit log** of every important action, which the application itself can only add to, never change.
- **Founder account** (the first admin, created by the database migrations) that can never be demoted,
  deactivated or deleted.

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring Security, JJWT (signed JWT access tokens), Spring Data JPA |
| Database | PostgreSQL 18, Flyway migrations, two database accounts (owner and least-privilege app account) |
| Frontend | Angular 22 (signals, signal forms), Tailwind CSS 4, spartan-ui |
| Tests | JUnit 5 + Testcontainers (real PostgreSQL), JaCoCo coverage, Vitest for the frontend |
| Runtime | Docker, Docker Compose, Nginx (serves the app and proxies `/api`), Caddy (HTTPS) |
| Delivery | GitHub Actions → GitHub Container Registry (ghcr.io) → SSH deploy to an AWS Lightsail server |
| Email | SMTP: Mailpit in development, Resend in production (SPF, DKIM and DMARC on the domain) |

How the parts fit together, the security design and the API reference are in
[ARCHITECTURE.md](ARCHITECTURE.md).

## Repository structure

```
├── backend/ordermanagement/   Spring Boot API (+ Dockerfile)
├── frontend/                  Angular application (+ Dockerfile, nginx.conf.template)   see frontend/README.md
├── database/init/             Script run once on an empty database: creates the app's account
├── deploy/deploy.sh           Run on the server by the CI deploy job (one commit at a time)
├── docker-compose.yml         Development stack
├── compose.prod.yaml          Production stack (images from ghcr.io)
├── Caddyfile                  HTTPS reverse proxy in front of the frontend
├── prod.env.example           Template of the production settings and secrets
├── .env.example               Template of the development settings and secrets
├── .github/workflows/ci.yml   Tests, images, deploy
└── screenshots/               The pictures in this file (demo data)
```

## Running it locally

Requirements: Docker Desktop. Java 21 and Node 24 are only needed to run the tests or work outside Docker.

1. Copy `.env.example` to `.env` and fill in every value. `.env` is git-ignored and is never committed.
   - `JWT_SECRET`: `openssl rand -base64 32`
   - `FOUNDER_PASSWORD_HASH`: a BCrypt hash of the founder's first password, between single quotes, for example
     `docker run --rm -it httpd:2.4-alpine htpasswd -nBC 12 ""` (keep what follows the first `:`)
2. Start everything:
   ```bash
   docker compose --profile app up -d --build
   ```
3. Open:
   - the application at <http://localhost:8081> and sign in with the founder's email and password;
   - every email the app sends at <http://localhost:8025> (Mailpit: nothing reaches a real inbox).

Stop with `docker compose --profile app down`. Always pass `--profile app` to `down` as well, otherwise the
backend and frontend containers are left behind. Add `-v` only to delete the local database.

### Tests

```bash
cd backend/ordermanagement && ./mvnw verify    # Docker must be running: the tests start a real PostgreSQL
cd frontend && npm ci && npx ng test --watch=false
```

The coverage report is written to `backend/ordermanagement/target/site/jacoco/index.html`.

### API documentation

The backend generates an OpenAPI description and a Swagger UI from the code, at
`/swagger-ui.html` and `/v3/api-docs` on the backend's own port (8080). The Docker development stack doesn't
publish that port. To use Swagger, run the backend from your IDE or temporarily add
`ports: ["127.0.0.1:8080:8080"]` to the `backend` service. Swagger is switched off in production
(`API_DOCS_ENABLED=false`). A summary of every endpoint is in [ARCHITECTURE.md](ARCHITECTURE.md#api-reference).

## Production

```
browser ──HTTPS──▶ Caddy (80/443, Let's Encrypt) ──▶ Nginx frontend ──/api──▶ Spring Boot ──▶ PostgreSQL
                                                                                   └──SMTP 587 + STARTTLS──▶ Resend
```

- One AWS Lightsail server (Ubuntu 24.04, 2 GB) runs the stack from `compose.prod.yaml` in `/opt/orderly`.
  Only ports 22, 80 and 443 are open. The database is reachable only from the backend.
- Every push to `main`: tests → images `ghcr.io/abdo-bouroumana/orderly-{backend,frontend}` tagged with the
  commit SHA (and `latest`) → the `deploy` job connects over SSH with a key that can only run
  `deploy/deploy.sh <sha>` → `docker compose up -d --wait`.
- Secrets live only in `/opt/orderly/prod.env` on the server and in the GitHub `production` environment, never
  in git. `prod.env.example` lists them.

### Day-to-day operations

On the server, as the `deploy` user, `dc` stands for
`docker compose -f /opt/orderly/compose.prod.yaml --env-file /opt/orderly/prod.env` (an alias in `~/.bashrc`).

| Task | How |
|---|---|
| Which version is running? | `cat /opt/orderly/DEPLOYED_SHA`, or `dc ps` (the image tag is the commit SHA) |
| State and logs | `dc ps`, `dc logs --tail 100 backend`, `docker stats --no-stream` |
| Roll back | Re-run the `deploy` job of an older successful run in GitHub Actions. That run's SHA is deployed again |
| Change `compose.prod.yaml`, `Caddyfile` or `deploy.sh` | Not shipped by the deploy job: copy the file to `/opt/orderly` with `scp`, then `dc up -d` (for the Caddyfile: `dc exec caddy caddy reload --config /etc/caddy/Caddyfile`) |
| Change a database password | First `ALTER ROLE … PASSWORD …` in the database, then `prod.env`, then `dc up -d`. The variables only apply to an empty database |
| Renew the ghcr.io pull token | New classic token with `read:packages` only, then `docker login ghcr.io` as `deploy` |
| Never | `dc down -v`: it deletes the database and the certificates |

## Status

Phases 0 to 12 of the rebuild roadmap are done: design, database, backend, security, features, tests,
frontend, containers, CI/CD and deployment. Still to do: database backups, monitoring and end-to-end tests.
