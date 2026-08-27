"""REST mutation → sync change feed hooks."""

from __future__ import annotations

from typing import Any

from sqlalchemy import event
from sqlalchemy.orm import Session

from backend.src.daily_core.sync.change_log import record_change

PENDING_KEY = "sync_pending"


def mark_sync(
    session: Session,
    profile_id: str,
    entity: Any,
    entity_type: str,
    operation: str,
) -> None:
    session.info.setdefault(PENDING_KEY, []).append(
        (profile_id, entity, entity_type, operation)
    )


@event.listens_for(Session, "before_commit")
def _flush_sync_pending(session: Session) -> None:
    pending = session.info.pop(PENDING_KEY, [])
    for profile_id, entity, entity_type, operation in pending:
        record_change(
            session,
            profile_id=profile_id,
            entity_type=entity_type,
            entity=entity,
            operation=operation,
        )


def register_sync_hooks() -> None:
    """Idempotent registration marker (listener registered at import)."""
