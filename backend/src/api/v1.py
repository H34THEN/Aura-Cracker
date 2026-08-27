"""Versioned API surface (`/api/v1`).

Legacy Oura/automation routes are shared with `/api` for Electron compatibility.
Daily Core routes are mounted only under `/api/v1`.
"""

from __future__ import annotations

from fastapi import APIRouter

from backend.src.api.routes import router as legacy_router
from backend.src.daily_core.routes import router as daily_core_router
from backend.src.daily_core.sync.routes import router as sync_router

router = APIRouter()
router.include_router(legacy_router)
router.include_router(daily_core_router)
router.include_router(sync_router)
