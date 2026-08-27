import os
import logging
import sys
import traceback
from pathlib import Path
from typing import Optional

from sqlalchemy import create_engine, event
from sqlalchemy.engine import Engine
from sqlalchemy.orm import sessionmaker, Session

from .models import Base

# Register Daily Core ORM tables with Base.metadata before create_all
import backend.src.daily_core.models  # noqa: F401,E402
import backend.src.daily_core.sync.hooks  # noqa: F401,E402 — registers before_commit listener
from .paths import get_database_path, get_db_backup_dir, get_user_data_dir

logger = logging.getLogger("Database")

engine: Optional[Engine] = None
SessionLocal: Optional[sessionmaker] = None
DB_PATH: Optional[str] = None
DATABASE_URL: Optional[str] = None
BASE_DIR: Optional[Path] = None


def _enable_foreign_keys(dbapi_conn, connection_record):
    cursor = dbapi_conn.cursor()
    cursor.execute("PRAGMA foreign_keys=ON")
    cursor.close()


def configure_database(data_dir: Optional[Path] = None) -> Engine:
    """
    (Re)configure the global SQLAlchemy engine.

    If data_dir is provided, paths.configure_paths is called first.
    Safe to call repeatedly (e.g. from tests).
    """
    global engine, SessionLocal, DB_PATH, DATABASE_URL, BASE_DIR

    if data_dir is not None:
        from .paths import configure_paths

        configure_paths(data_dir)

    BASE_DIR = get_user_data_dir()
    DB_PATH = str(get_database_path())
    DATABASE_URL = f"sqlite:///{DB_PATH}"

    try:
        test_file = Path(BASE_DIR) / "write_test.tmp"
        with open(test_file, "w", encoding="utf-8") as f:
            f.write("test")
        test_file.unlink(missing_ok=True)
    except Exception as e:
        crash_file = Path.home() / "Documents" / "aura_cracker_backend_crash.txt"
        try:
            crash_file.parent.mkdir(parents=True, exist_ok=True)
            with open(crash_file, "w", encoding="utf-8") as f:
                f.write(f"Database Config CRASH: {e}\n")
                f.write(traceback.format_exc())
        except Exception:
            pass
        raise

    if engine is not None:
        engine.dispose()

    engine = create_engine(
        DATABASE_URL,
        echo=False,
        connect_args={"check_same_thread": False},
    )
    event.listen(engine, "connect", _enable_foreign_keys)
    SessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=engine)
    return engine


def get_engine() -> Engine:
    if engine is None:
        configure_database()
    assert engine is not None
    return engine


def init_db() -> int:
    """
    Create ORM tables if missing, then run schema migrations.
    Returns the resulting schema version.
    """
    from backend.src.migrations import run_migrations

    eng = get_engine()
    try:
        Base.metadata.create_all(bind=eng)
        version = run_migrations(
            eng,
            db_path=Path(DB_PATH) if DB_PATH else get_database_path(),
            backup_dir=get_db_backup_dir(),
        )
        from backend.src.daily_core.profile_service import ensure_primary_profile

        assert SessionLocal is not None
        db = SessionLocal()
        try:
            ensure_primary_profile(db)
        finally:
            db.close()
        logger.info("Database initialized at %s (schema v%s)", DB_PATH, version)
        return version
    except Exception as e:
        logger.error("Failed to initialize database: %s", e)
        raise


def get_db():
    """FastAPI dependency yielding a DB session."""
    if SessionLocal is None:
        configure_database()
    assert SessionLocal is not None
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()


# Configure on import for Electron/desktop compatibility (unless tests set env early)
if os.environ.get("AURA_SKIP_DB_AUTOCONFIG") != "1":
    try:
        configure_database()
    except Exception as e:
        logger.error("Database autoconfig failed: %s", e)
        if os.environ.get("AURA_ALLOW_DB_BOOT_FAILURE") != "1":
            # Preserve prior hard-fail behavior for production boots
            crash_file = Path.home() / "Documents" / "aura_cracker_backend_crash.txt"
            try:
                with open(crash_file, "w", encoding="utf-8") as f:
                    f.write(f"Database Config CRASH: {e}\n")
                    f.write(traceback.format_exc())
            except Exception:
                pass
            sys.exit(1)
