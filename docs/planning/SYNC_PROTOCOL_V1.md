# Sync protocol v1

Base path: `/api/v1/sync` (authenticated in server mode).

## Cursor

Monotonic integer **`sequence`** on `sync_changes`. Clients pull with `cursor` = last applied sequence. Never use `updated_at` alone as the cursor.

## Bootstrap

`GET /sync/bootstrap` → profile metadata, current max cursor, entity type lists.

## Pull

`POST /sync/pull` `{ "cursor": 0, "limit": 100 }` → ordered changes with full entity payloads (aggregates include children).

## Push

`POST /sync/push` with mutation list:

- `mutation_id` — client UUID for idempotency (stored in `applied_mutations`)
- `entity_type`, `entity_id`, `operation`, `base_revision`, `payload`

Results: `applied`, `conflict`, `invalid`, `not_found` (replays return prior `applied`).

## Aggregates (atomic)

`recipe`, `saved_meal`, `exercise`, `workout_session` include child rows in payload.

## Tombstones

Soft-deletes emit `operation: delete` with tombstone fields in payload.

## Pagination

Pull returns `has_more`; advance `cursor` to last item's `sequence` until `has_more` is false.
