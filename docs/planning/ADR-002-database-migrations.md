# ADR: Database Migration Strategy

- Status: Accepted (W3)
- Date: 2026-08-27

## Context

The inherited app used `Base.metadata.create_all` only — no schema versioning.
Future Daily Core tables require safe upgrades without wiping Oura data.

## Decision

Use a lightweight ordered migration runner (not Alembic in W3):

- Table `schema_migrations(version, description, applied_at)`
- Python migrations in `backend/src/migrations/versions/`
- Startup: `create_all` then `run_migrations`
- Existing DBs with Oura tables but no version row are **stamped** as v1
- Each migration runs in a transaction; failure aborts and rolls back
- Optional pre-migration file backup under `db_backups/`

Current schema version: **1** (baseline Oura schema).

## Adding a migration

1. Create `versions/v00N_name.py` with `migration = Migration(...)`
2. Append to `versions/MIGRATIONS`
3. Add a pytest covering upgrade on a temp DB

## Consequences

- No silent destructive upgrades
- Compatible with standalone server and Electron
- Alembic remains an option later if complexity grows
