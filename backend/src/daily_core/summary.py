"""Deterministic daily aggregation for Today dashboard clients."""

from __future__ import annotations

from datetime import date

from sqlalchemy import select
from sqlalchemy.orm import Session

from backend.src.daily_core.habit_utils import habit_completion_status
from backend.src.daily_core.models import (
    FastSession,
    FoodDiaryEntry,
    Habit,
    HabitEntry,
    Profile,
    WeightEntry,
    WorkoutSession,
)
from backend.src.daily_core.nutrition_utils import sum_snapshots
from backend.src.daily_core.schemas import (
    DailySummaryResponse,
    FastSessionResponse,
    HabitDailyStatus,
    NutritionDailyTotals,
    WeightEntryResponse,
)
from backend.src.daily_core.time_utils import ensure_utc, utc_now
from backend.src.models import Activity, Readiness, Sleep


def _fast_response(fast: FastSession) -> FastSessionResponse:
    duration = None
    end = fast.ended_at or utc_now()
    if fast.started_at:
        duration = int((ensure_utc(end) - ensure_utc(fast.started_at)).total_seconds())
    return FastSessionResponse(
        id=fast.id,
        profile_id=fast.profile_id,
        created_at=fast.created_at,
        updated_at=fast.updated_at,
        revision=fast.revision,
        started_at=fast.started_at,
        ended_at=fast.ended_at,
        target_duration_seconds=fast.target_duration_seconds,
        preset_label=fast.preset_label,
        log_date=fast.log_date,
        timezone=fast.timezone,
        notes=fast.notes,
        duration_seconds=duration if fast.ended_at or duration else None,
        is_active=fast.ended_at is None,
    )


def build_daily_summary(db: Session, profile: Profile, day: date) -> DailySummaryResponse:
    oura = _oura_summary(db, day)
    habits = _habits_summary(db, profile, day)
    nutrition = _nutrition_summary(db, profile, day)
    fasting = _fasting_summary(db, profile, day)
    weight = _weight_summary(db, profile, day)
    workouts = _workouts_summary(db, profile, day)
    return DailySummaryResponse(
        date=day,
        profile_id=profile.id,
        oura=oura,
        habits=habits,
        nutrition=nutrition,
        fasting=fasting,
        weight=weight,
        workouts=workouts,
    )


def _oura_summary(db: Session, day: date) -> dict | None:
    sleep = db.scalar(select(Sleep).where(Sleep.day == day))
    activity = db.scalar(select(Activity).where(Activity.day == day))
    readiness = db.scalar(select(Readiness).where(Readiness.day == day))
    if not any([sleep, activity, readiness]):
        return None
    return {
        "sleep_score": sleep.score if sleep else None,
        "activity_score": activity.score if activity else None,
        "readiness_score": readiness.score if readiness else None,
        "steps": activity.steps if activity else None,
    }


def _habits_summary(db: Session, profile: Profile, day: date) -> list[HabitDailyStatus]:
    habits = db.scalars(
        select(Habit).where(
            Habit.profile_id == profile.id,
            Habit.deleted_at.is_(None),
            Habit.status == "active",
        )
    ).all()
    out: list[HabitDailyStatus] = []
    for habit in habits:
        entries = db.scalars(
            select(HabitEntry).where(
                HabitEntry.habit_id == habit.id,
                HabitEntry.deleted_at.is_(None),
                HabitEntry.log_date == day,
            )
        ).all()
        status = habit_completion_status(habit, day, list(entries))
        out.append(HabitDailyStatus(**status))
    return out


def _nutrition_summary(db: Session, profile: Profile, day: date) -> NutritionDailyTotals:
    entries = db.scalars(
        select(FoodDiaryEntry).where(
            FoodDiaryEntry.profile_id == profile.id,
            FoodDiaryEntry.deleted_at.is_(None),
            FoodDiaryEntry.log_date == day,
        )
    ).all()
    totals = sum_snapshots([e.nutrient_snapshot for e in entries])
    return NutritionDailyTotals(log_date=day, totals=totals, entry_count=len(entries))


def _fasting_summary(db: Session, profile: Profile, day: date):
    active = db.scalar(
        select(FastSession).where(
            FastSession.profile_id == profile.id,
            FastSession.deleted_at.is_(None),
            FastSession.ended_at.is_(None),
        )
    )
    if active:
        return _fast_response(active)
    ended = db.scalar(
        select(FastSession)
        .where(
            FastSession.profile_id == profile.id,
            FastSession.deleted_at.is_(None),
            FastSession.log_date == day,
        )
        .order_by(FastSession.started_at.desc())
        .limit(1)
    )
    return _fast_response(ended) if ended else None


def _weight_summary(db: Session, profile: Profile, day: date):
    row = db.scalar(
        select(WeightEntry)
        .where(
            WeightEntry.profile_id == profile.id,
            WeightEntry.deleted_at.is_(None),
            WeightEntry.log_date == day,
        )
        .order_by(WeightEntry.measured_at.desc())
        .limit(1)
    )
    return WeightEntryResponse.model_validate(row) if row else None


def _workouts_summary(db: Session, profile: Profile, day: date) -> list[dict]:
    sessions = db.scalars(
        select(WorkoutSession).where(
            WorkoutSession.profile_id == profile.id,
            WorkoutSession.deleted_at.is_(None),
            WorkoutSession.log_date == day,
        )
    ).all()
    return [
        {
            "id": s.id,
            "title": s.title,
            "session_type": s.session_type,
            "status": s.status,
            "started_at": s.started_at.isoformat(),
            "ended_at": s.ended_at.isoformat() if s.ended_at else None,
        }
        for s in sessions
    ]
