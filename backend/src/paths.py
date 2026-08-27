"""Canonical Aura-Cracker runtime filesystem paths.

All backend components must resolve storage through this module.
Tests may call ``configure_paths(tmp_path)`` to isolate from real user data.
"""

from __future__ import annotations

import logging
import os
import sys
import tempfile
from pathlib import Path
from typing import Optional

logger = logging.getLogger("Paths")

_APP_NAME = "AuraCracker"
_override_data_dir: Optional[Path] = None


def configure_paths(data_dir: Optional[Path] = None) -> Path:
    """Set (or clear) an explicit data-directory override and ensure it exists."""
    global _override_data_dir
    if data_dir is None:
        _override_data_dir = None
        return get_user_data_dir()
    path = Path(data_dir).expanduser().resolve()
    path.mkdir(parents=True, exist_ok=True)
    _override_data_dir = path
    return path


def get_user_data_dir() -> Path:
    """
    Platform-specific (or overridden) user data directory.

    - Override: configure_paths() / AURA_DATA_DIR
    - Windows: %APPDATA%/AuraCracker
    - macOS: ~/Library/Application Support/AuraCracker
    - Linux: ~/.local/share/AuraCracker
    """
    if _override_data_dir is not None:
        return _override_data_dir

    # Late import avoids circular import at module load in some test orders
    try:
        from backend.src.settings import get_settings

        settings_dir = get_settings().data_dir
        if settings_dir is not None:
            path = Path(settings_dir).expanduser().resolve()
            path.mkdir(parents=True, exist_ok=True)
            return path
    except Exception as e:
        logger.debug("Settings data_dir unavailable: %s", e)

    if sys.platform == "win32":
        appdata = os.getenv("APPDATA")
        path = Path(appdata) / _APP_NAME if appdata else Path.home() / _APP_NAME
    elif sys.platform == "darwin":
        path = Path.home() / "Library" / "Application Support" / _APP_NAME
    else:
        path = Path.home() / ".local" / "share" / _APP_NAME

    try:
        path.mkdir(parents=True, exist_ok=True)
    except Exception as e:
        fallback = Path.home() / ".aura_cracker"
        logger.warning(
            "Failed to create user data dir at %s. Falling back to %s. Error: %s",
            path,
            fallback,
            e,
        )
        path = fallback
        try:
            path.mkdir(parents=True, exist_ok=True)
        except Exception:
            pass

    return path


def get_database_path() -> Path:
    return get_user_data_dir() / "oura_database.db"


def get_config_path() -> Path:
    return get_user_data_dir() / "oura_config.json"


def get_dashboard_path() -> Path:
    return get_user_data_dir() / "oura_dashboard.json"


def get_log_dir() -> Path:
    path = get_user_data_dir()
    path.mkdir(parents=True, exist_ok=True)
    return path


def get_backend_log_path() -> Path:
    return get_log_dir() / "backend_debug.log"


def get_session_path() -> Path:
    """Playwright Oura membership session (always under user data, not cwd)."""
    return get_user_data_dir() / "oura_session.json"


def get_browsers_dir() -> Path:
    path = get_user_data_dir() / "browsers"
    path.mkdir(parents=True, exist_ok=True)
    return path


def get_import_temp_dir() -> Path:
    path = get_user_data_dir() / "imports"
    path.mkdir(parents=True, exist_ok=True)
    return path


def get_db_backup_dir() -> Path:
    path = get_user_data_dir() / "db_backups"
    path.mkdir(parents=True, exist_ok=True)
    return path


def make_temp_dir(prefix: str = "auracracker-") -> Path:
    return Path(tempfile.mkdtemp(prefix=prefix))
