from pathlib import Path

from sqlalchemy import create_engine, text

from backend.src.database import configure_database, init_db, get_engine
from backend.src.migrations import get_schema_version, run_migrations
from backend.src.migrations.base import CURRENT_SCHEMA_VERSION
from backend.src.paths import configure_paths, get_database_path
from backend.src.models import Base


def test_init_db_sets_schema_version(data_dir: Path):
    eng = get_engine()
    with eng.connect() as conn:
        assert get_schema_version(conn) == CURRENT_SCHEMA_VERSION


def test_migration_idempotent(data_dir: Path):
    eng = get_engine()
    v1 = run_migrations(eng, db_path=get_database_path())
    v2 = run_migrations(eng, db_path=get_database_path())
    assert v1 == v2 == CURRENT_SCHEMA_VERSION


def test_stamp_existing_database(tmp_path: Path, monkeypatch):
    monkeypatch.setenv("AURA_DATA_DIR", str(tmp_path))
    from backend.src.settings import reset_settings_cache

    reset_settings_cache()
    configure_paths(tmp_path)
    db_path = tmp_path / "oura_database.db"
    eng = create_engine(f"sqlite:///{db_path}")
    Base.metadata.create_all(eng)
    version = run_migrations(eng, db_path=db_path, backup_dir=tmp_path / "backups")
    assert version == CURRENT_SCHEMA_VERSION
    with eng.connect() as conn:
        assert get_schema_version(conn) == CURRENT_SCHEMA_VERSION
        row = conn.execute(
            text("SELECT name FROM sqlite_master WHERE name='sleep'")
        ).fetchone()
        assert row is not None


def test_failed_migration_does_not_stamp(tmp_path: Path, monkeypatch):
    """Failed migration must not record a new schema version."""
    from backend.src.migrations.base import Migration
    from backend.src.migrations import versions as versions_pkg

    monkeypatch.setenv("AURA_DATA_DIR", str(tmp_path))
    from backend.src.settings import reset_settings_cache

    reset_settings_cache()
    configure_paths(tmp_path)
    configure_database(tmp_path)
    init_db()

    def boom(conn):
        conn.execute(text("CREATE TABLE migration_probe (id INTEGER PRIMARY KEY)"))
        conn.execute(text("INSERT INTO migration_probe (id) VALUES (1)"))
        raise RuntimeError("intentional migration failure")

    bad = Migration(version=999, description="failing probe", upgrade=boom)
    original = list(versions_pkg.MIGRATIONS)
    monkeypatch.setattr(versions_pkg, "MIGRATIONS", original + [bad])

    eng = get_engine()
    try:
        run_migrations(eng, db_path=get_database_path())
        assert False, "expected migration failure"
    except RuntimeError:
        pass

    with eng.connect() as conn:
        assert get_schema_version(conn) == CURRENT_SCHEMA_VERSION
        rows = conn.execute(
            text("SELECT version FROM schema_migrations WHERE version=999")
        ).fetchall()
        assert rows == []
