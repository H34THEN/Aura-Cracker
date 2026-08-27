# ADR: Single-User API Authentication Foundation

- Status: Accepted (W3)
- Date: 2026-08-27

## Context

The backend previously had no Aura-Cracker client authentication and used
`allow_origins=["*"]`. Android/web against a non-loopback host would expose
health data.

## Decision

Minimal single-user bearer token:

- Env: `AURA_API_TOKEN`
- Header: `Authorization: Bearer <token>`
- Constant-time compare (`hmac.compare_digest`)
- Required when `AURA_MODE=server` **or** bind host is not loopback
- `/health`, `/api/health`, `/api/v1/health` remain unauthenticated liveness probes
- Desktop-local loopback remains open for Electron compatibility

Not in scope: OAuth, social login, multi-tenant accounts, refresh tokens.

## Consequences

- Tokens must never be committed to Git
- Future clients inject the token via `VITE_API_TOKEN` / secure storage
