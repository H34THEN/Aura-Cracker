"""Pytest fixtures — hermetic temp data dirs, never touch real user DB."""

from __future__ import annotations

import os
import zipfile
from pathlib import Path

import pytest

# Ensure imports that autoconfigure DB do not hard-exit in CI/dev
os.environ.setdefault("AURA_ALLOW_DB_BOOT_FAILURE", "1")


@pytest.fixture
def data_dir(tmp_path: Path, monkeypatch: pytest.MonkeyPatch) -> Path:
    monkeypatch.setenv("AURA_DATA_DIR", str(tmp_path))
    monkeypatch.setenv("AURA_MODE", "desktop-local")
    monkeypatch.setenv("AURA_HOST", "127.0.0.1")
    monkeypatch.setenv("AURA_PORT", "8000")
    monkeypatch.delenv("AURA_API_TOKEN", raising=False)
    monkeypatch.setenv(
        "AURA_CORS_ORIGINS",
        "http://localhost:5173,http://127.0.0.1:5173",
    )

    from backend.src.settings import reset_settings_cache
    from backend.src.paths import configure_paths
    from backend.src.database import configure_database, init_db
    from backend.src.config import config_manager
    from backend.src.automation import automator

    reset_settings_cache()
    configure_paths(tmp_path)
    configure_database(tmp_path)
    init_db()
    config_manager.reload_paths()
    automator.refresh_paths()
    return tmp_path


@pytest.fixture
def app_client(data_dir: Path):
    from fastapi.testclient import TestClient
    from backend.src.api.main import create_app

    application = create_app()
    with TestClient(application) as client:
        yield client


@pytest.fixture
def server_client(tmp_path: Path, monkeypatch: pytest.MonkeyPatch):
    """Non-loopback / server-mode client requiring bearer token."""
    token = "test-token-not-a-secret-for-ci"
    monkeypatch.setenv("AURA_DATA_DIR", str(tmp_path))
    monkeypatch.setenv("AURA_MODE", "server")
    monkeypatch.setenv("AURA_HOST", "0.0.0.0")
    monkeypatch.setenv("AURA_API_TOKEN", token)
    monkeypatch.setenv("AURA_CORS_ORIGINS", "http://localhost:5173,http://127.0.0.1:5173")

    from backend.src.settings import reset_settings_cache
    from backend.src.paths import configure_paths
    from backend.src.database import configure_database, init_db
    from backend.src.config import config_manager
    from backend.src.api.main import create_app
    from fastapi.testclient import TestClient

    reset_settings_cache()
    configure_paths(tmp_path)
    configure_database(tmp_path)
    init_db()
    config_manager.reload_paths()

    application = create_app()
    with TestClient(application) as client:
        yield client, token


def _write_csv(path: Path, header: str, rows: list[str]) -> None:
    path.write_text(header + "\n" + "\n".join(rows) + "\n", encoding="utf-8")


@pytest.fixture
def fixtures_dir(tmp_path: Path) -> Path:
    root = tmp_path / "fixtures"
    root.mkdir()
    return root


@pytest.fixture
def valid_export_zip(fixtures_dir: Path) -> Path:
    export = fixtures_dir / "valid"
    export.mkdir()
    _write_csv(
        export / "dailysleep.csv",
        "id;day;score",
        ["sleep-1;2024-01-01;85", "sleep-2;2024-01-02;90"],
    )
    _write_csv(
        export / "dailyactivity.csv",
        "id;day;score;steps",
        ["act-1;2024-01-01;70;5000", "act-2;2024-01-02;75;6000"],
    )
    zip_path = fixtures_dir / "valid.zip"
    with zipfile.ZipFile(zip_path, "w") as zf:
        for f in export.iterdir():
            zf.write(f, arcname=f.name)
    return zip_path


@pytest.fixture
def corrupt_zip(fixtures_dir: Path) -> Path:
    path = fixtures_dir / "corrupt.zip"
    path.write_bytes(b"not-a-zip-file")
    return path


@pytest.fixture
def empty_export_zip(fixtures_dir: Path) -> Path:
    export = fixtures_dir / "empty"
    export.mkdir()
    zip_path = fixtures_dir / "empty.zip"
    with zipfile.ZipFile(zip_path, "w") as zf:
        zf.writestr("readme.txt", "no csvs here")
    return zip_path


@pytest.fixture
def partial_then_fail_zip(fixtures_dir: Path) -> Path:
    """Valid sleep + activity; tests will force failure mid-import."""
    export = fixtures_dir / "partial"
    export.mkdir()
    _write_csv(
        export / "dailysleep.csv",
        "id;day;score",
        ["sleep-1;2024-02-01;80"],
    )
    _write_csv(
        export / "dailyactivity.csv",
        "id;day;score;steps",
        ["act-1;2024-02-01;60;1000"],
    )
    zip_path = fixtures_dir / "partial.zip"
    with zipfile.ZipFile(zip_path, "w") as zf:
        for f in export.iterdir():
            zf.write(f, arcname=f.name)
    return zip_path
