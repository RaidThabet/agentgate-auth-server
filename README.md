# AgentGate Authorization Server

University prototype of a **Spring Authorization Server** that registers AI agents as OAuth 2.0 clients, issues signed JWTs via Client Credentials, and records human approval of sensitive actions.

This is a demo. It is not a production identity platform.

## Requirements

- Java 25 (the version this project was generated with)
- Maven Wrapper (`./mvnw`)
- Docker + Docker Compose (optional, for the containerized run)

Version note: the implementation plan targeted Spring Boot 3.5.x / Java 21 / Spring Authorization Server 1.5.x. This project was generated on **Spring Boot 4.2.0 / Java 25**, which brings **Spring Authorization Server 7.2.0** from the Boot BOM. The plan's scope is implemented against that newer SAS API; versions are managed by the Boot parent.

## Run

```bash
./mvnw spring-boot:run
```

The app listens on **port 9000**.

Override demo passwords if you want:

```bash
export AGENTGATE_ADMIN_PASSWORD='your-admin-password'
export AGENTGATE_APPROVER_PASSWORD='your-approver-password'
./mvnw spring-boot:run
```

## Run with Docker

The repository ships a multi-stage `Dockerfile` (build on `eclipse-temurin:25-jdk`, run on `eclipse-temurin:25-jre`) and a `docker-compose.yml`.

With Compose:

```bash
export AGENTGATE_ADMIN_PASSWORD='your-admin-password'
export AGENTGATE_APPROVER_PASSWORD='your-approver-password'
docker compose up --build -d
docker compose logs -f
```

Or with plain Docker:

```bash
docker build -t agentgate-auth-server .
docker run --rm -p 9000:9000 \
  -e AGENTGATE_ADMIN_PASSWORD='your-admin-password' \
  -e AGENTGATE_APPROVER_PASSWORD='your-approver-password' \
  agentgate-auth-server
```

Both expose **port 9000**. Passwords fall back to the demo defaults if the variables are unset. The Compose service also reads them from a local `.env` file. State is still in memory, so `docker compose down` discards everything.

## Demo accounts

| Username   | Role           | Default password (demo only) |
|------------|----------------|------------------------------|
| `admin`    | `ROLE_ADMIN`   | `changeme-admin`             |
| `approver` | `ROLE_APPROVER`| `changeme-approver`          |

These are in-memory users. They reset when the process restarts. Do not reuse them outside this prototype.

## Human login and OIDC

Humans log in with Spring Security form login at `/login` using the accounts above. OIDC discovery is enabled at `http://localhost:9000/.well-known/openid-configuration`.

No OIDC client is pre-registered: the plan makes a test Authorization Code + PKCE client conditional on an existing dashboard. Human login and approvals are exercised through the bundled **AgentGate dashboard** (`../frontend_ai_approval`), which signs in with the same form login and calls the approval API.

## Limitations (intentional)

- Registered agents, users, authorizations, approvals, and the RSA signing key live **in memory**.
- Everything is wiped on restart. Tokens from a previous run will not validate.
- No database, Redis, Kafka, Keycloak, multi-tenancy, or dynamic client registration protocol.
- Human login is Spring Security form login. The UI lives in the separate frontend project.
- Revoking an agent blocks new token requests immediately. Access tokens issued before revocation remain valid until they expire (15 minutes); there is no denylist.
- Approval records bind an agent, action, and resource id. A production system should also bind canonical action parameters and prevent replay.

## Register an agent (admin)

The admin API uses session authentication and keeps CSRF protection enabled. Log in with form login first, then send the CSRF token in the `X-CSRF-TOKEN` header (the default Spring Security header name; it is **not** `X-XSRF-TOKEN` unless a cookie CSRF repository is configured).

```bash
# 1. Fetch the login page to get a session cookie and the CSRF token.
curl -s -c cookies.txt http://localhost:9000/login -o login.html
CSRF=$(grep -o 'name="_csrf"[^>]*value="[^"]*"' login.html | sed 's/.*value="//;s/"//')

# 2. Log in as the demo admin.
curl -s -b cookies.txt -c cookies.txt -X POST http://localhost:9000/login \
  -d "username=admin&password=changeme-admin&_csrf=$CSRF"

# 3. The CSRF token is rotated after login, so fetch a fresh one.
CSRF=$(curl -s -b cookies.txt -c cookies.txt http://localhost:9000/login \
  | grep -o 'name="_csrf"[^>]*value="[^"]*"' | sed 's/.*value="//;s/"//')

# 4. Register the agent.
curl -s -b cookies.txt -X POST http://localhost:9000/api/admin/agents \
  -H "Content-Type: application/json" \
  -H "X-CSRF-TOKEN: $CSRF" \
  -d '{
    "name": "calendar-agent",
    "description": "Demo agent for calendar tools",
    "scopes": ["tools.read", "tools.invoke"]
  }'
```

Allowed scopes: `tools.read`, `tools.invoke`. Unknown scopes return **400**.

The response includes `clientId` and `clientSecret` **once**. The secret is never stored in recoverable form and is never returned by `GET /api/admin/agents`.

List registered agents (admin session, no CSRF needed for `GET`):

```bash
curl -s -b cookies.txt http://localhost:9000/api/admin/agents
```

Revoke an agent (admin session + CSRF). The client is removed, so new token requests fail with `invalid_client`; the agent stays listed with `"revoked": true` so its approvals remain readable:

```bash
curl -s -b cookies.txt -X POST http://localhost:9000/api/admin/agents/{id}/revoke \
  -H "X-CSRF-TOKEN: $CSRF"
```

## Request a token (agent)

```bash
curl -u "$CLIENT_ID:$CLIENT_SECRET" \
  -X POST http://localhost:9000/oauth2/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=client_credentials&scope=tools.read"
```

## Inspect JWT claims

Decode the `access_token` (for example at jwt.io, or `jq` after splitting the payload). Agent tokens include SAS standard claims plus:

```json
{
  "principal_type": "agent",
  "agent_id": "<agent-uuid>",
  "scope": "tools.read"
}
```

Public key: `GET http://localhost:9000/oauth2/jwks`  
Discovery: `GET http://localhost:9000/.well-known/oauth-authorization-server`

## Call the protected demo tool

```bash
curl http://localhost:9000/api/tools/demo \
  -H "Authorization: Bearer $ACCESS_TOKEN"
```

- no / invalid token → **401**
- valid token without `tools.read` → **403**
- valid token with `tools.read` → **200**

Issuer / JWKS for a separate resource API: `http://localhost:9000` and `http://localhost:9000/oauth2/jwks`. Expected claims: `principal_type=agent`, `agent_id`, scope `tools.read` / `tools.invoke`.

## Approvals

Create (authenticated trusted caller, e.g. admin session or an agent bearer token). Requests authenticated with a `Bearer` token skip CSRF; session-authenticated requests need the `X-CSRF-TOKEN` header:

```bash
# With an agent token (no CSRF needed).
curl -s -X POST http://localhost:9000/api/approvals \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "agentId": "<agent-uuid>",
    "action": "calendar.event.delete",
    "resourceId": "event-123",
    "description": "Delete an existing calendar event"
  }'
```

Decide (approver or admin). Only `PENDING` can be decided. Already decided → **409**. With a session, send `X-CSRF-TOKEN`:

```bash
curl -s -b cookies.txt -X POST http://localhost:9000/api/approvals/{id}/decision \
  -H "Content-Type: application/json" \
  -H "X-CSRF-TOKEN: $CSRF" \
  -d '{ "decision": "APPROVED" }'
```

Read status before executing the action:

```http
GET /api/approvals/{id}
```

List approvals (any authenticated session), optionally filtered by status. Newest first; each item includes the agent's `agentName` for display:

```http
GET /api/approvals
GET /api/approvals?status=PENDING
```

`status` accepts `PENDING`, `APPROVED`, or `REJECTED`; anything else returns **400**.

## Tests

```bash
./mvnw test
```
