"""Shared sync-ready record helpers and query filters."""

from __future__ import annotations

import uuid
from datetime import datetime
from typing import Any, Generic, Optional, Type, TypeVar

from sqlalchemy import Select, select
from sqlalchemy.orm import Session

from backend.src.daily_core.exceptions import NotFoundError, RevisionConflictError
from backend.src.daily_core.time_utils import utc_now

T = TypeVar("T")


def new_uuid() -> str:
    return str(uuid.uuid4())


def not_deleted(stmt: Select) -> Select:
    """Filter soft-deleted rows out of list queries."""
    # Applied per-model in services; placeholder for documentation.
    return stmt


def active_only(model: Type[T], stmt: Select) -> Select:
    if hasattr(model, "deleted_at"):
        return stmt.where(getattr(model, "deleted_at").is_(None))
    return stmt


def get_or_404(session: Session, model: Type[T], record_id: str, **filters) -> T:
    stmt = select(model).where(model.id == record_id)  # type: ignore[attr-defined]
    if hasattr(model, "deleted_at"):
        stmt = stmt.where(model.deleted_at.is_(None))  # type: ignore[attr-defined]
    for key, val in filters.items():
        stmt = stmt.where(getattr(model, key) == val)
    row = session.scalar(stmt)
    if row is None:
        raise NotFoundError(f"{model.__name__} not found")
    return row


def apply_sync_create(
    entity: Any,
    *,
    profile_id: str,
    record_id: str | None = None,
) -> None:
    now = utc_now()
    entity.id = record_id or new_uuid()
    entity.profile_id = profile_id
    entity.created_at = now
    entity.updated_at = now
    entity.deleted_at = None
    entity.revision = 1


def apply_sync_update(
    entity: Any,
    *,
    expected_revision: int | None,
    updates: dict[str, Any],
) -> None:
    if expected_revision is not None and entity.revision != expected_revision:
        raise RevisionConflictError(expected_revision, entity.revision)
    for key, value in updates.items():
        setattr(entity, key, value)
    entity.revision += 1
    entity.updated_at = utc_now()


def soft_delete(entity: Any, *, expected_revision: int | None = None) -> None:
    if expected_revision is not None and entity.revision != expected_revision:
        raise RevisionConflictError(expected_revision, entity.revision)
    entity.deleted_at = utc_now()
    entity.revision += 1
    entity.updated_at = utc_now()
