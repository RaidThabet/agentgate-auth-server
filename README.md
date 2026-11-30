# AgentGate Authorization Server

University prototype of a **Spring Authorization Server** that registers AI agents as OAuth 2.0 clients, issues signed JWTs via Client Credentials, and records human approval of sensitive actions.

This is a demo. It is not a production identity platform.

## Requirements

- Java 25 (the version this project was generated with)
- Maven Wrapper (`./mvnw`)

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

## Demo accounts

| Username   | Role           | Default password (demo only) |
|------------|----------------|------------------------------|
| `admin`    | `ROLE_ADMIN`   | `changeme-admin`             |
| `approver` | `ROLE_APPROVER`| `changeme-approver`          |

These are in-memory users. They reset when the process restarts. Do not reuse them outside this prototype.

## Limitations (intentional)

- Registered agents, users, authorizations, approvals, and the RSA signing key live **in memory**.
- Everything is wiped on restart. Tokens from a previous run will not validate.
- No database, Redis, Kafka, Keycloak, multi-tenancy, or dynamic client registration protocol.
- Human login is Spring Security form login. There is no dashboard in this service.
- Approval records bind an agent, action, and resource id. A production system should also bind canonical action parameters and prevent replay.

## Register an agent (admin)

Log in as `admin` (form login at `/login`) and send a CSRF-protected request, or use a test/session client. Example after an authenticated admin session:

```bash
curl -b cookies.txt -c cookies.txt -X POST http://localhost:9000/api/admin/agents \
  -H "Content-Type: application/json" \
  -H "X-XSRF-TOKEN: $CSRF" \
  -d '{
    "name": "calendar-agent",
    "description": "Demo agent for calendar tools",
    "scopes": ["tools.read", "tools.invoke"]
  }'
```

Allowed scopes: `tools.read`, `tools.invoke`. Unknown scopes return **400**.

The response includes `clientId` and `clientSecret` **once**. The secret is never stored in recoverable form and is never returned by `GET /api/admin/agents`.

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

Create (authenticated trusted caller, e.g. admin):

```json
POST /api/approvals
{
  "agentId": "<agent-uuid>",
  "action": "calendar.event.delete",
  "resourceId": "event-123",
  "description": "Delete an existing calendar event"
}
```

Decide (approver or admin). Only `PENDING` can be decided. Already decided → **409**.

```json
POST /api/approvals/{id}/decision
{ "decision": "APPROVED" }
```

Read status before executing the action:

```http
GET /api/approvals/{id}
```

## Tests

```bash
./mvnw test
```
