# ADR-012: Sync conflict policy

## Status
Accepted (W5)

## Decision
- Server returns HTTP 200 push result `status: conflict` on stale `base_revision` (no silent overwrite).
- Android stores conflicts in `sync_conflicts` for diagnostics; no auto merge in W5.

## Consequences
- User data preserved on both sides until a future merge UI.
