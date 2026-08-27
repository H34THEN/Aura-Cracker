"""Primary profile bootstrap for single-user-first MVP."""

from __future__ import annotations

from sqlalchemy import select
from sqlalchemy.orm import Session

from backend.src.daily_core.base import new_uuid
from backend.src.daily_core.models import Profile
from backend.src.daily_core.time_utils import utc_now

PRIMARY_PROFILE_NAME = "Primary"


def ensure_primary_profile(session: Session) -> Profile:
    """Create the default primary profile idempotently."""
    existing = session.scalar(
        select(Profile).where(Profile.is_primary.is_(True)).limit(1)
    )
    if existing:
        return existing

    now = utc_now()
    profile = Profile(
        id=new_uuid(),
        display_name=PRIMARY_PROFILE_NAME,
        is_primary=True,
        created_at=now,
        updated_at=now,
    )
    session.add(profile)
    session.commit()
    session.refresh(profile)
    return profile


def get_primary_profile(session: Session) -> Profile:
    profile = session.scalar(
        select(Profile).where(Profile.is_primary.is_(True)).limit(1)
    )
    if profile is None:
        profile = ensure_primary_profile(session)
    return profile
