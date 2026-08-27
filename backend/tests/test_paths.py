from pathlib import Path

from backend.src.llm import DataAnalyst
from backend.src.paths import (
    configure_paths,
    get_database_path,
    get_session_path,
    get_user_data_dir,
)


def test_paths_override(data_dir: Path):
    assert get_user_data_dir() == data_dir.resolve()
    assert get_database_path() == data_dir.resolve() / "oura_database.db"
    assert get_session_path() == data_dir.resolve() / "oura_session.json"


def test_ai_uses_canonical_db_path(data_dir: Path, monkeypatch):
    # Avoid constructing real Ollama/network during init of ChatOllama if possible
    class FakeLLM:
        def __init__(self, *a, **k):
            pass

    class FakeSQLDatabase:
        def __init__(self, *a, **k):
            pass

        @classmethod
        def from_uri(cls, uri):
            inst = cls()
            inst.uri = uri
            return inst

    monkeypatch.setattr("backend.src.llm.ChatOllama", FakeLLM)
    monkeypatch.setattr("backend.src.llm.SQLDatabase", FakeSQLDatabase)

    analyst = DataAnalyst()
    assert analyst.db_path == str(get_database_path())
    assert str(get_user_data_dir()) in analyst.db_path
    assert "backend/oura_database.db" not in analyst.db_path.replace("\\", "/")
