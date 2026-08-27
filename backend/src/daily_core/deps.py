"""FastAPI dependencies for Daily Core routes."""

from __future__ import annotations

from fastapi import Depends
from sqlalchemy.orm import Session

from backend.src.database import get_db
from backend.src.daily_core.models import Profile
from backend.src.daily_core.profile_service import get_primary_profile


def get_current_profile(db: Session = Depends(get_db)) -> Profile:
    return get_primary_profile(db)
