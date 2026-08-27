# ADR-011: Android Room + outbox

## Status
Accepted (W5)

## Decision
- Room is the UI source of truth; Retrofit is transport only.
- Local writes persist entity + outbox row in one Room transaction.
- `SyncCoordinator` pushes outbox then pulls changes; cursor advances only after successful apply.

## Consequences
- Offline-first UX; sync is eventual.
