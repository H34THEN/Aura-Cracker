# ADR-009: Server change-sequence sync feed

## Status
Accepted (W5)

## Decision
- Append-only `sync_changes` table with autoincrement `sequence` as the sole pull cursor.
- REST mutations record changes via `mark_sync` hooks; push API records on apply.
- Payloads are serialized entity snapshots (aggregates include children).

## Consequences
- Clients cannot miss changes between pages if they advance cursor to last seen sequence.
- `updated_at` is informational only.
