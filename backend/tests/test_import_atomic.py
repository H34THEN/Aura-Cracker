from pathlib import Path

from backend.src import database
from backend.src.ingestion import OuraParser
from backend.src.ingestion.base import IngestionBase
from backend.src.models import Sleep, Activity
from sqlalchemy import select, func


def _count(session, model):
    return session.execute(select(func.count()).select_from(model)).scalar_one()


def _session():
    assert database.SessionLocal is not None
    return database.SessionLocal()


def test_valid_import_and_duplicate(data_dir: Path, valid_export_zip: Path):
    db = _session()
    try:
        parser = OuraParser(db)
        parser.parse_zip(str(valid_export_zip))
        assert _count(db, Sleep) == 2
        assert _count(db, Activity) == 2

        parser2 = OuraParser(db)
        parser2.parse_zip(str(valid_export_zip))
        assert _count(db, Sleep) == 2
        assert _count(db, Activity) == 2
    finally:
        db.close()


def test_corrupt_zip_raises(data_dir: Path, corrupt_zip: Path):
    db = _session()
    try:
        parser = OuraParser(db)
        try:
            parser.parse_zip(str(corrupt_zip))
            assert False, "expected ValueError"
        except ValueError:
            pass
        assert _count(db, Sleep) == 0
    finally:
        db.close()


def test_empty_export_ok(data_dir: Path, empty_export_zip: Path):
    db = _session()
    try:
        parser = OuraParser(db)
        parser.parse_zip(str(empty_export_zip))
        assert _count(db, Sleep) == 0
    finally:
        db.close()


def test_atomic_rollback_on_mid_import_failure(
    data_dir: Path, partial_then_fail_zip: Path, monkeypatch
):
    db = _session()
    try:
        calls = {"n": 0}
        original = IngestionBase._upsert

        def flaky(self, model, data, index_elements):
            calls["n"] += 1
            if calls["n"] >= 2:
                raise RuntimeError("simulated mid-import failure")
            return original(self, model, data, index_elements)

        monkeypatch.setattr(IngestionBase, "_upsert", flaky)

        parser = OuraParser(db)
        try:
            parser.parse_zip(str(partial_then_fail_zip))
            assert False, "expected failure"
        except RuntimeError:
            pass

        db.expire_all()
        assert _count(db, Sleep) == 0
        assert _count(db, Activity) == 0
    finally:
        db.close()
