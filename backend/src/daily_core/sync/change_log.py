"""Record domain mutations in the monotonic sync change feed."""

from __future__ import annotations

from sqlalchemy import func, select
from sqlalchemy.orm import Session

from backend.src.daily_core.sync.models import SyncChange
from backend.src.daily_core.sync.serializer import dumps_payload, serialize_entity
from backend.src.daily_core.time_utils import utc_now


def record_change(
    session: Session,
    *,
    profile_id: str,
    entity_type: str,
    entity: object,
    operation: str,
) -> int:
    """Append a change-feed entry in the current transaction. Returns sequence."""
    payload = serialize_entity(session, entity_type, entity)
    change = SyncChange(
        profile_id=profile_id,
        entity_type=entity_type,
        entity_id=payload["id"],
        operation=operation,
        revision=int(payload["revision"]),
        changed_at=utc_now(),
        payload_json=dumps_payload(payload),
    )
    session.add(change)
    session.flush()
    return int(change.sequence)


def get_max_sequence(session: Session, profile_id: str) -> int:
    val = session.scalar(
        select(func.max(SyncChange.sequence)).where(SyncChange.profile_id == profile_id)
    )
    return int(val or 0)


def pull_changes(
    session: Session,
    *,
    profile_id: str,
    cursor: int,
    limit: int,
) -> tuple[list[SyncChange], int, bool]:
    limit = min(max(limit, 1), 500)
    rows = session.scalars(
        select(SyncChange)
        .where(SyncChange.profile_id == profile_id, SyncChange.sequence > cursor)
        .order_by(SyncChange.sequence.asc())
        .limit(limit + 1)
    ).all()
    has_more = len(rows) > limit
    page = rows[:limit]
    new_cursor = page[-1].sequence if page else cursor
    return page, new_cursor, has_more
