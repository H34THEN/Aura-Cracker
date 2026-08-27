"""Pydantic schemas for `/api/v1/sync` endpoints."""

from __future__ import annotations

from typing import Any, Literal, Optional

from pydantic import BaseModel, Field


class SyncBootstrapResponse(BaseModel):
    profile_id: str
    profile_display_name: str
    cursor: int
    entity_types: list[str]
    aggregate_entity_types: list[str]


class SyncChangeItem(BaseModel):
    sequence: int
    entity_type: str
    entity_id: str
    operation: str
    revision: int
    changed_at: str
    payload: dict[str, Any]


class SyncPullRequest(BaseModel):
    cursor: int = 0
    limit: int = Field(default=100, ge=1, le=500)


class SyncPullResponse(BaseModel):
    changes: list[SyncChangeItem]
    cursor: int
    has_more: bool


class SyncMutationPush(BaseModel):
    mutation_id: str
    entity_type: str
    entity_id: str
    operation: Literal["create", "update", "delete"]
    base_revision: Optional[int] = None
    payload: dict[str, Any] = Field(default_factory=dict)


class SyncPushRequest(BaseModel):
    mutations: list[SyncMutationPush]


class SyncMutationResult(BaseModel):
    mutation_id: str
    status: str
    server_revision: Optional[int] = None
    sync_sequence: Optional[int] = None
    message: Optional[str] = None


class SyncPushResponse(BaseModel):
    results: list[SyncMutationResult]
    cursor: int


class SyncStatusResponse(BaseModel):
    cursor: int
    pending_changes_estimate: int
