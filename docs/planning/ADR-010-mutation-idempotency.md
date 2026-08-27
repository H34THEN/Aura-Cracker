# ADR-010: Client mutation idempotency

## Status
Accepted (W5)

## Decision
- Each push mutation carries client `mutation_id` (UUID).
- `applied_mutations` stores outcomes permanently for personal DB scale.
- Replays return original status without duplicating domain rows.

## Consequences
- Safe offline retry on flaky mobile networks.
