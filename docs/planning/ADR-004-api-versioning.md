# ADR: API Versioning Strategy

- Status: Accepted (W3)
- Date: 2026-08-27

## Context

Android and web need a stable contract. Electron already calls `/api/...`.

## Decision

- Handlers are defined once in `backend/src/api/routes.py` (paths without `/api` prefix)
- Mounted at:
  - `/api/...` — legacy Electron / current UI
  - `/api/v1/...` — versioned shared-client surface
- Same implementation; no duplicated business logic
- Deprecation path: keep `/api` until Electron/web migrate fully to `/api/v1`, then document removal in a later ADR

Daily Core endpoints (habits, nutrition, …) will be added under `/api/v1` in later phases.

## Consequences

- Clients should prefer `/api/v1` going forward
- Breaking changes require `/api/v2` rather than mutating v1 silently
