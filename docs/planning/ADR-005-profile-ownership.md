# ADR-005: Profile ownership strategy

## Status
Accepted (W4)

## Context
Aura-Cracker is single-user-first but must support household profiles later without destructive schema changes.

## Decision
- Introduce `profiles` table with UUID PK.
- Seed one `is_primary=true` profile idempotently at DB init.
- All Daily Core user records carry `profile_id`.
- MVP APIs default to the primary profile via `get_current_profile` dependency.
- Legacy Oura import tables remain unscoped in W4; treated as primary-profile data conceptually.

## Consequences
- Future multi-profile work adds profile selection to auth/API without rewriting Daily Core tables.
- No household login or profile CRUD UI in W4.
