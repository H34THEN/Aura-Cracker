"""Authenticated Daily Core sync API routes."""

from __future__ import annotations

import logging

from fastapi import APIRouter, Depends
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from backend.src.daily_core.deps import get_current_profile
from backend.src.daily_core.exceptions import DailyCoreError, RevisionConflictError
from backend.src.daily_core.models import Profile
from backend.src.daily_core.sync.change_log import get_max_sequence, pull_changes
from backend.src.daily_core.sync.entity_types import AGGREGATE_ENTITIES, ALL_SYNC_ENTITIES
from backend.src.daily_core.sync.models import SyncChange
from backend.src.daily_core.sync.push import apply_push_mutation
from backend.src.daily_core.sync.schemas import (
    SyncBootstrapResponse,
    SyncChangeItem,
    SyncMutationResult,
    SyncPullRequest,
    SyncPullResponse,
    SyncPushRequest,
    SyncPushResponse,
    SyncStatusResponse,
)
from backend.src.daily_core.sync.serializer import loads_payload
from backend.src.database import get_db

logger = logging.getLogger("SyncAPI")

router = APIRouter(prefix="/sync", tags=["sync"])


@router.get("/bootstrap", response_model=SyncBootstrapResponse)
def sync_bootstrap(profile: Profile = Depends(get_current_profile), db: Session = Depends(get_db)):
    cursor = get_max_sequence(db, profile.id)
    return SyncBootstrapResponse(
        profile_id=profile.id,
        profile_display_name=profile.display_name,
        cursor=cursor,
        entity_types=sorted(ALL_SYNC_ENTITIES),
        aggregate_entity_types=sorted(AGGREGATE_ENTITIES),
    )


@router.get("/status", response_model=SyncStatusResponse)
def sync_status(profile: Profile = Depends(get_current_profile), db: Session = Depends(get_db)):
    cursor = get_max_sequence(db, profile.id)
    count = db.scalar(
        select(func.count())
        .select_from(SyncChange)
        .where(SyncChange.profile_id == profile.id)
    )
    return SyncStatusResponse(cursor=cursor, pending_changes_estimate=int(count or 0))


@router.post("/pull", response_model=SyncPullResponse)
def sync_pull(
    body: SyncPullRequest,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    rows, new_cursor, has_more = pull_changes(
        db, profile_id=profile.id, cursor=body.cursor, limit=body.limit
    )
    changes = [
        SyncChangeItem(
            sequence=row.sequence,
            entity_type=row.entity_type,
            entity_id=row.entity_id,
            operation=row.operation,
            revision=row.revision,
            changed_at=row.changed_at.isoformat(),
            payload=loads_payload(row.payload_json),
        )
        for row in rows
    ]
    db.commit()
    return SyncPullResponse(changes=changes, cursor=new_cursor, has_more=has_more)


@router.post("/push", response_model=SyncPushResponse)
def sync_push(
    body: SyncPushRequest,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    results: list[SyncMutationResult] = []
    for mutation in body.mutations:
        try:
            with db.begin_nested():
                status, revision, seq = apply_push_mutation(
                    db,
                    profile_id=profile.id,
                    mutation_id=mutation.mutation_id,
                    entity_type=mutation.entity_type,
                    entity_id=mutation.entity_id,
                    operation=mutation.operation,
                    base_revision=mutation.base_revision,
                    payload=mutation.payload,
                )
            results.append(
                SyncMutationResult(
                    mutation_id=mutation.mutation_id,
                    status=status,
                    server_revision=revision,
                    sync_sequence=seq,
                )
            )
        except RevisionConflictError as exc:
            results.append(
                SyncMutationResult(
                    mutation_id=mutation.mutation_id,
                    status="conflict",
                    message=exc.message,
                )
            )
        except DailyCoreError as exc:
            results.append(
                SyncMutationResult(
                    mutation_id=mutation.mutation_id,
                    status="invalid",
                    message=exc.message,
                )
            )
    db.commit()
    cursor = get_max_sequence(db, profile.id)
    return SyncPushResponse(results=results, cursor=cursor)
