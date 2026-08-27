"""Migration runner types and helpers."""

from __future__ import annotations

import logging
import shutil
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Callable, List

from sqlalchemy import text
from sqlalchemy.engine import Connection, Engine

logger = logging.getLogger("Migrations")

CURRENT_SCHEMA_VERSION = 3


@dataclass(frozen=True)
class Migration:
    version: int
    description: str
    upgrade: Callable[[Connection], None]


def ensure_migration_table(conn: Connection) -> None:
    conn.execute(
        text(
            """
            CREATE TABLE IF NOT EXISTS schema_migrations (
                version INTEGER PRIMARY KEY,
                description TEXT NOT NULL,
                applied_at TEXT NOT NULL
            )
            """
        )
    )


def get_applied_versions(conn: Connection) -> List[int]:
    ensure_migration_table(conn)
    rows = conn.execute(
        text("SELECT version FROM schema_migrations ORDER BY version ASC")
    ).fetchall()
    return [int(r[0]) for r in rows]


def get_schema_version(conn: Connection) -> int:
    versions = get_applied_versions(conn)
    return versions[-1] if versions else 0


def _oura_tables_exist(conn: Connection) -> bool:
    row = conn.execute(
        text(
            "SELECT 1 FROM sqlite_master WHERE type='table' AND name='sleep' LIMIT 1"
        )
    ).fetchone()
    return row is not None


def stamp_version(conn: Connection, version: int, description: str) -> None:
    conn.execute(
        text(
            "INSERT OR IGNORE INTO schema_migrations (version, description, applied_at) "
            "VALUES (:version, :description, :applied_at)"
        ),
        {
            "version": version,
            "description": description,
            "applied_at": datetime.now(timezone.utc).isoformat(),
        },
    )


def backup_database(db_path: Path, backup_dir: Path) -> Path | None:
    if not db_path.exists():
        return None
    backup_dir.mkdir(parents=True, exist_ok=True)
    stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%SZ")
    dest = backup_dir / f"oura_database.pre-migrate.{stamp}.db"
    shutil.copy2(db_path, dest)
    logger.info("Pre-migration backup written to %s", dest)
    return dest


def run_migrations(
    engine: Engine,
    db_path: Path | None = None,
    backup_dir: Path | None = None,
) -> int:
    """Apply pending migrations. Returns resulting schema version."""
    from backend.src.migrations.versions import MIGRATIONS

    if db_path and backup_dir and db_path.exists():
        with engine.connect() as conn:
            applied = set(get_applied_versions(conn))
            pending = [m for m in MIGRATIONS if m.version not in applied]
            needs_stamp = _oura_tables_exist(conn) and not applied
        if pending or needs_stamp:
            try:
                backup_database(db_path, backup_dir)
            except Exception as e:
                logger.warning("Could not create pre-migration backup: %s", e)

    with engine.begin() as conn:
        ensure_migration_table(conn)
        applied = set(get_applied_versions(conn))

        if not applied and _oura_tables_exist(conn):
            stamp_version(
                conn, 1, "baseline: stamp existing Aura-Cracker/Oura schema"
            )
            applied.add(1)
            logger.info("Stamped existing database as schema version 1")

        for migration in MIGRATIONS:
            if migration.version in applied:
                continue
            logger.info(
                "Applying migration v%s: %s",
                migration.version,
                migration.description,
            )
            try:
                migration.upgrade(conn)
                stamp_version(conn, migration.version, migration.description)
            except Exception:
                logger.exception(
                    "Migration v%s failed; aborting (transaction rolled back)",
                    migration.version,
                )
                raise

        version = get_schema_version(conn)
        logger.info("Database schema version: %s", version)
        return version
