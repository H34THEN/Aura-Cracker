"""Migration v3 — sync change feed and mutation idempotency ledger."""

from __future__ import annotations

from sqlalchemy import text
from sqlalchemy.engine import Connection

from backend.src.migrations.base import Migration

_DDL = """
CREATE TABLE IF NOT EXISTS sync_changes (
    sequence INTEGER PRIMARY KEY AUTOINCREMENT,
    profile_id TEXT NOT NULL,
    entity_type TEXT NOT NULL,
    entity_id TEXT NOT NULL,
    operation TEXT NOT NULL,
    revision INTEGER NOT NULL,
    changed_at TEXT NOT NULL,
    payload_json TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_sync_changes_profile_sequence ON sync_changes (profile_id, sequence);
CREATE INDEX IF NOT EXISTS ix_sync_changes_profile_id ON sync_changes (profile_id);

CREATE TABLE IF NOT EXISTS applied_mutations (
    mutation_id TEXT PRIMARY KEY,
    profile_id TEXT NOT NULL,
    entity_type TEXT NOT NULL,
    entity_id TEXT NOT NULL,
    operation TEXT NOT NULL,
    result_status TEXT NOT NULL,
    server_revision INTEGER,
    sync_sequence INTEGER,
    applied_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_applied_mutations_profile ON applied_mutations (profile_id);
"""


def upgrade(conn: Connection) -> None:
    for statement in _DDL.split(";"):
        sql = statement.strip()
        if sql:
            conn.execute(text(sql))


migration = Migration(
    version=3,
    description="Sync protocol: change feed sequence + applied mutation ledger",
    upgrade=upgrade,
)
