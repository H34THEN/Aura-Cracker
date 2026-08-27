# ADR-006: Sync-ready UUID, revision, and tombstone metadata

## Status
Accepted (W4)

## Context
Android Room + offline outbox will need stable IDs and conflict detection without replacing primary keys later.

## Decision
Syncable root records include:
- UUID `id` (client may supply on create)
- `profile_id`, `created_at`, `updated_at` (UTC)
- optional `deleted_at` tombstone
- monotonic `revision` incremented on each update/delete

Updates accept `revision`; stale values return **HTTP 409** (`revision_conflict`). List endpoints exclude `deleted_at != NULL`.

Join/child rows (servings, sets, ingredients) omit revision/tombstone unless they become independently syncable later.

No sync queue, change feed, or device registry in W4.

## Consequences
- Offline clients can generate IDs and detect conflicts early.
- Full sync protocol remains a later phase.
