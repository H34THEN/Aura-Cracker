# ADR: Server Operating Modes / Standalone Backend

- Status: Accepted (W3)
- Date: 2026-08-27

## Context

Aura-Cracker inherited an Electron-spawned localhost FastAPI process. The product
direction is a self-hosted personal health platform with Android, web, and
Electron clients talking to one canonical server.

## Decision

Support two operating modes via `AURA_MODE`:

| Mode | Default bind | Auth |
|------|--------------|------|
| `desktop-local` (default) | `127.0.0.1:8000` | Not required on loopback |
| `server` | Configurable; default host still `127.0.0.1` unless overridden | Bearer token **required** |

Standalone entrypoint:

```bash
python -m backend.src
```

Electron may continue to spawn the backend for desktop UX. Electron is **not**
the long-term owner of the canonical datastore.

## Consequences

- Loopback remains the safe default (never silently bind `0.0.0.0`).
- Non-loopback or `server` mode requires `AURA_API_TOKEN`.
- CORS origins are explicit lists from `AURA_CORS_ORIGINS`.
