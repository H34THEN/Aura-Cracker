"""Daily Core foundation: profile, sync metadata, units, migration v2."""

from __future__ import annotations

import uuid
from datetime import date, datetime, timezone

import pytest
from sqlalchemy import select, text

from backend.src.daily_core.base import new_uuid
from backend.src.daily_core.models import Habit, Profile
from backend.src.daily_core.profile_service import ensure_primary_profile, get_primary_profile
from backend.src.daily_core.units import normalize_weight
from backend.src.database import get_engine, init_db
from backend.src.migrations.base import CURRENT_SCHEMA_VERSION
from backend.src.migrations import get_schema_version


def test_schema_reaches_v3(data_dir):
    assert CURRENT_SCHEMA_VERSION == 3
    with get_engine().connect() as conn:
        assert get_schema_version(conn) == 3


def test_primary_profile_idempotent(data_dir):
    from backend.src.database import SessionLocal

    assert SessionLocal is not None
    db = SessionLocal()
    try:
        p1 = ensure_primary_profile(db)
        p2 = ensure_primary_profile(db)
        assert p1.id == p2.id
        assert p2.is_primary is True
    finally:
        db.close()


def test_client_provided_uuid(app_client):
    habit_id = str(uuid.uuid4())
    res = app_client.post(
        "/api/v1/habits",
        json={
            "id": habit_id,
            "name": "Water",
            "measurement_type": "count",
            "target_value": 8,
            "start_date": "2024-06-01",
            "schedule_type": "daily",
        },
    )
    assert res.status_code == 201
    assert res.json()["id"] == habit_id


def test_revision_conflict(app_client):
    created = app_client.post(
        "/api/v1/habits",
        json={
            "name": "Meditate",
            "measurement_type": "boolean",
            "start_date": "2024-06-01",
            "schedule_type": "daily",
        },
    ).json()
    ok = app_client.patch(
        f"/api/v1/habits/{created['id']}",
        json={"revision": created["revision"], "name": "Meditate daily"},
    )
    assert ok.status_code == 200
    conflict = app_client.patch(
        f"/api/v1/habits/{created['id']}",
        json={"revision": created["revision"], "name": "Stale"},
    )
    assert conflict.status_code == 409
    assert conflict.json()["code"] == "revision_conflict"


def test_soft_delete_hidden_from_list(app_client):
    created = app_client.post(
        "/api/v1/habits",
        json={
            "name": "Temp",
            "measurement_type": "boolean",
            "start_date": "2024-06-01",
            "schedule_type": "daily",
        },
    ).json()
    entry = app_client.post(
        f"/api/v1/habits/{created['id']}/entries",
        json={"log_date": "2024-06-01", "value": 1},
    ).json()
    deleted = app_client.delete(
        f"/api/v1/habits/entries/{entry['id']}?revision={entry['revision']}"
    )
    assert deleted.status_code == 204
    listed = app_client.get(f"/api/v1/habits/{created['id']}/entries").json()
    assert listed == []


def test_weight_unit_normalization():
    assert normalize_weight(154, "lb") == pytest.approx(69.853, rel=1e-3)
    assert normalize_weight(70, "kg") == 70.0


def test_v1_upgrade_from_v1_only_oura_tables(tmp_path, monkeypatch):
    """Simulate pre-W4 DB: Oura tables exist, schema stamped v1."""
    monkeypatch.setenv("AURA_DATA_DIR", str(tmp_path))
    from backend.src.settings import reset_settings_cache
    from backend.src.paths import configure_paths
    from backend.src.database import configure_database

    reset_settings_cache()
    configure_paths(tmp_path)
    configure_database(tmp_path)
    eng = get_engine()
    with eng.begin() as conn:
        conn.execute(
            text(
                "CREATE TABLE sleep (id TEXT PRIMARY KEY, day TEXT, score INTEGER)"
            )
        )
        conn.execute(
            text(
                "CREATE TABLE schema_migrations (version INTEGER PRIMARY KEY, "
                "description TEXT NOT NULL, applied_at TEXT NOT NULL)"
            )
        )
        conn.execute(
            text(
                "INSERT INTO schema_migrations (version, description, applied_at) "
                "VALUES (1, 'baseline', '2024-01-01T00:00:00+00:00')"
            )
        )
    from backend.src.migrations import run_migrations
    from backend.src.paths import get_database_path

    version = run_migrations(eng, db_path=get_database_path(), backup_dir=tmp_path / "bk")
    assert version == CURRENT_SCHEMA_VERSION
    with eng.connect() as conn:
        row = conn.execute(
            text("SELECT name FROM sqlite_master WHERE name='profiles'")
        ).fetchone()
        assert row is not None
