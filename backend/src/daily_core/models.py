"""Daily Core SQLAlchemy models — sync-ready user-authored records."""

from __future__ import annotations

from datetime import date, datetime
from typing import Optional

from sqlalchemy import (
    Boolean,
    Date,
    DateTime,
    Float,
    ForeignKey,
    Index,
    Integer,
    JSON,
    String,
    Text,
)
from sqlalchemy.orm import Mapped, mapped_column

from backend.src.models import Base


class SyncRecordMixin:
    """UUID identity + profile ownership + revision/tombstone metadata."""

    id: Mapped[str] = mapped_column(String(36), primary_key=True)
    profile_id: Mapped[str] = mapped_column(
        String(36), ForeignKey("profiles.id"), index=True
    )
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    deleted_at: Mapped[Optional[datetime]] = mapped_column(
        DateTime(timezone=True), nullable=True
    )
    revision: Mapped[int] = mapped_column(Integer, default=1)


class Profile(Base):
    __tablename__ = "profiles"

    id: Mapped[str] = mapped_column(String(36), primary_key=True)
    display_name: Mapped[str] = mapped_column(String(128))
    is_primary: Mapped[bool] = mapped_column(Boolean, default=False, index=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))


# --- Habits ---


class Habit(Base, SyncRecordMixin):
    __tablename__ = "habits"
    __table_args__ = (
        Index("ix_habits_profile_status", "profile_id", "status"),
    )

    name: Mapped[str] = mapped_column(String(256))
    description: Mapped[Optional[str]] = mapped_column(Text, nullable=True)
    measurement_type: Mapped[str] = mapped_column(String(32))
    target_value: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    unit: Mapped[Optional[str]] = mapped_column(String(32), nullable=True)
    status: Mapped[str] = mapped_column(String(16), default="active")
    start_date: Mapped[date] = mapped_column(Date)
    end_date: Mapped[Optional[date]] = mapped_column(Date, nullable=True)
    schedule_type: Mapped[str] = mapped_column(String(32))
    schedule_config: Mapped[dict] = mapped_column(JSON, default=dict)
    timezone: Mapped[str] = mapped_column(String(64), default="UTC")


class HabitEntry(Base, SyncRecordMixin):
    __tablename__ = "habit_entries"
    __table_args__ = (
        Index("ix_habit_entries_habit_date", "habit_id", "log_date"),
        Index("ix_habit_entries_profile_date", "profile_id", "log_date"),
    )

    habit_id: Mapped[str] = mapped_column(String(36), ForeignKey("habits.id"))
    log_date: Mapped[date] = mapped_column(Date)
    event_at: Mapped[Optional[datetime]] = mapped_column(
        DateTime(timezone=True), nullable=True
    )
    value: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    notes: Mapped[Optional[str]] = mapped_column(Text, nullable=True)
    timezone: Mapped[str] = mapped_column(String(64), default="UTC")


# --- Nutrition ---


class Food(Base, SyncRecordMixin):
    __tablename__ = "foods"
    __table_args__ = (
        Index("ix_foods_profile_name", "profile_id", "name"),
        Index("ix_foods_barcode", "barcode"),
        Index("ix_foods_provider", "provider_name", "provider_record_id"),
    )

    name: Mapped[str] = mapped_column(String(256))
    brand: Mapped[Optional[str]] = mapped_column(String(256), nullable=True)
    barcode: Mapped[Optional[str]] = mapped_column(String(64), nullable=True)
    provider_name: Mapped[Optional[str]] = mapped_column(String(64), nullable=True)
    provider_record_id: Mapped[Optional[str]] = mapped_column(String(128), nullable=True)
    source: Mapped[str] = mapped_column(String(32), default="manual")
    energy_kcal: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    protein_g: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    carbohydrate_g: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    fat_g: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    fiber_g: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    sugar_g: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    sodium_mg: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    extra_nutrients: Mapped[Optional[dict]] = mapped_column(JSON, nullable=True)


class FoodServing(Base):
    __tablename__ = "food_servings"

    id: Mapped[str] = mapped_column(String(36), primary_key=True)
    food_id: Mapped[str] = mapped_column(String(36), ForeignKey("foods.id"), index=True)
    label: Mapped[str] = mapped_column(String(128))
    amount: Mapped[float] = mapped_column(Float)
    unit: Mapped[str] = mapped_column(String(32))
    grams_equivalent: Mapped[Optional[float]] = mapped_column(Float, nullable=True)


class FoodDiaryEntry(Base, SyncRecordMixin):
    __tablename__ = "food_diary_entries"
    __table_args__ = (
        Index("ix_food_diary_profile_date", "profile_id", "log_date"),
    )

    logged_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    log_date: Mapped[date] = mapped_column(Date)
    timezone: Mapped[str] = mapped_column(String(64))
    meal_category: Mapped[Optional[str]] = mapped_column(String(64), nullable=True)
    serving_amount: Mapped[float] = mapped_column(Float)
    serving_unit: Mapped[str] = mapped_column(String(32))
    food_id: Mapped[Optional[str]] = mapped_column(
        String(36), ForeignKey("foods.id"), nullable=True
    )
    food_name_snapshot: Mapped[str] = mapped_column(String(256))
    nutrient_snapshot: Mapped[dict] = mapped_column(JSON, default=dict)
    notes: Mapped[Optional[str]] = mapped_column(Text, nullable=True)


class Recipe(Base, SyncRecordMixin):
    __tablename__ = "recipes"

    name: Mapped[str] = mapped_column(String(256))
    servings_yield: Mapped[float] = mapped_column(Float, default=1.0)
    notes: Mapped[Optional[str]] = mapped_column(Text, nullable=True)


class RecipeIngredient(Base):
    __tablename__ = "recipe_ingredients"

    id: Mapped[str] = mapped_column(String(36), primary_key=True)
    recipe_id: Mapped[str] = mapped_column(String(36), ForeignKey("recipes.id"), index=True)
    food_id: Mapped[Optional[str]] = mapped_column(
        String(36), ForeignKey("foods.id"), nullable=True
    )
    food_name: Mapped[str] = mapped_column(String(256))
    serving_amount: Mapped[float] = mapped_column(Float)
    serving_unit: Mapped[str] = mapped_column(String(32))
    nutrient_snapshot: Mapped[dict] = mapped_column(JSON, default=dict)
    order_index: Mapped[int] = mapped_column(Integer, default=0)


class SavedMeal(Base, SyncRecordMixin):
    __tablename__ = "saved_meals"

    name: Mapped[str] = mapped_column(String(256))
    notes: Mapped[Optional[str]] = mapped_column(Text, nullable=True)


class SavedMealItem(Base):
    __tablename__ = "saved_meal_items"

    id: Mapped[str] = mapped_column(String(36), primary_key=True)
    saved_meal_id: Mapped[str] = mapped_column(
        String(36), ForeignKey("saved_meals.id"), index=True
    )
    food_id: Mapped[Optional[str]] = mapped_column(
        String(36), ForeignKey("foods.id"), nullable=True
    )
    food_name: Mapped[str] = mapped_column(String(256))
    serving_amount: Mapped[float] = mapped_column(Float)
    serving_unit: Mapped[str] = mapped_column(String(32))
    nutrient_snapshot: Mapped[dict] = mapped_column(JSON, default=dict)
    order_index: Mapped[int] = mapped_column(Integer, default=0)


# --- Fasting ---


class FastSession(Base, SyncRecordMixin):
    __tablename__ = "fast_sessions"
    __table_args__ = (
        Index("ix_fast_sessions_profile_active", "profile_id", "ended_at"),
        Index("ix_fast_sessions_profile_started", "profile_id", "started_at"),
    )

    started_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    ended_at: Mapped[Optional[datetime]] = mapped_column(
        DateTime(timezone=True), nullable=True
    )
    target_duration_seconds: Mapped[Optional[int]] = mapped_column(Integer, nullable=True)
    preset_label: Mapped[Optional[str]] = mapped_column(String(32), nullable=True)
    log_date: Mapped[date] = mapped_column(Date)
    timezone: Mapped[str] = mapped_column(String(64))
    notes: Mapped[Optional[str]] = mapped_column(Text, nullable=True)


# --- Weight / body ---


class WeightEntry(Base, SyncRecordMixin):
    __tablename__ = "weight_entries"
    __table_args__ = (
        Index("ix_weight_entries_profile_date", "profile_id", "log_date"),
    )

    measured_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    log_date: Mapped[date] = mapped_column(Date)
    timezone: Mapped[str] = mapped_column(String(64))
    weight_kg: Mapped[float] = mapped_column(Float)
    input_unit: Mapped[Optional[str]] = mapped_column(String(16), nullable=True)
    source: Mapped[str] = mapped_column(String(32), default="manual")
    notes: Mapped[Optional[str]] = mapped_column(Text, nullable=True)


class BodyMeasurementEntry(Base, SyncRecordMixin):
    __tablename__ = "body_measurement_entries"
    __table_args__ = (
        Index("ix_body_measurements_profile_date", "profile_id", "log_date"),
    )

    measured_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    log_date: Mapped[date] = mapped_column(Date)
    timezone: Mapped[str] = mapped_column(String(64))
    measurement_type: Mapped[str] = mapped_column(String(64))
    value: Mapped[float] = mapped_column(Float)
    unit: Mapped[str] = mapped_column(String(32))
    source: Mapped[str] = mapped_column(String(32), default="manual")
    notes: Mapped[Optional[str]] = mapped_column(Text, nullable=True)


# --- Exercise / workouts ---


class Exercise(Base, SyncRecordMixin):
    __tablename__ = "exercises"
    __table_args__ = (
        Index("ix_exercises_profile_type", "profile_id", "exercise_type"),
        Index("ix_exercises_profile_name", "profile_id", "name"),
    )

    name: Mapped[str] = mapped_column(String(256))
    exercise_type: Mapped[str] = mapped_column(String(32))
    movement_pattern: Mapped[Optional[str]] = mapped_column(String(64), nullable=True)
    equipment: Mapped[Optional[str]] = mapped_column(String(128), nullable=True)
    muscle_groups: Mapped[Optional[list]] = mapped_column(JSON, nullable=True)
    instructions: Mapped[Optional[str]] = mapped_column(Text, nullable=True)
    is_bodyweight: Mapped[bool] = mapped_column(Boolean, default=False)
    status: Mapped[str] = mapped_column(String(16), default="active")


class ExerciseVideo(Base):
    __tablename__ = "exercise_videos"

    id: Mapped[str] = mapped_column(String(36), primary_key=True)
    exercise_id: Mapped[str] = mapped_column(
        String(36), ForeignKey("exercises.id"), index=True
    )
    url: Mapped[str] = mapped_column(String(2048))
    provider_type: Mapped[str] = mapped_column(String(64))
    title: Mapped[Optional[str]] = mapped_column(String(256), nullable=True)
    creator: Mapped[Optional[str]] = mapped_column(String(256), nullable=True)
    start_offset_seconds: Mapped[Optional[int]] = mapped_column(Integer, nullable=True)
    notes: Mapped[Optional[str]] = mapped_column(Text, nullable=True)


class WorkoutSession(Base, SyncRecordMixin):
    __tablename__ = "workout_sessions"
    __table_args__ = (
        Index("ix_workout_sessions_profile_date", "profile_id", "log_date"),
    )

    started_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    ended_at: Mapped[Optional[datetime]] = mapped_column(
        DateTime(timezone=True), nullable=True
    )
    log_date: Mapped[date] = mapped_column(Date)
    timezone: Mapped[str] = mapped_column(String(64))
    title: Mapped[Optional[str]] = mapped_column(String(256), nullable=True)
    session_type: Mapped[str] = mapped_column(String(32), default="other")
    notes: Mapped[Optional[str]] = mapped_column(Text, nullable=True)
    rpe: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    status: Mapped[str] = mapped_column(String(16), default="in_progress")


class WorkoutSessionExercise(Base):
    __tablename__ = "workout_session_exercises"

    id: Mapped[str] = mapped_column(String(36), primary_key=True)
    session_id: Mapped[str] = mapped_column(
        String(36), ForeignKey("workout_sessions.id"), index=True
    )
    exercise_id: Mapped[Optional[str]] = mapped_column(
        String(36), ForeignKey("exercises.id"), nullable=True
    )
    exercise_name: Mapped[str] = mapped_column(String(256))
    order_index: Mapped[int] = mapped_column(Integer, default=0)
    notes: Mapped[Optional[str]] = mapped_column(Text, nullable=True)


class WorkoutSet(Base):
    __tablename__ = "workout_sets"

    id: Mapped[str] = mapped_column(String(36), primary_key=True)
    session_exercise_id: Mapped[str] = mapped_column(
        String(36), ForeignKey("workout_session_exercises.id"), index=True
    )
    order_index: Mapped[int] = mapped_column(Integer, default=0)
    reps: Mapped[Optional[int]] = mapped_column(Integer, nullable=True)
    load_kg: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    duration_seconds: Mapped[Optional[int]] = mapped_column(Integer, nullable=True)
    distance_m: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    rpe: Mapped[Optional[float]] = mapped_column(Float, nullable=True)
    rir: Mapped[Optional[int]] = mapped_column(Integer, nullable=True)
    rest_seconds: Mapped[Optional[int]] = mapped_column(Integer, nullable=True)
    notes: Mapped[Optional[str]] = mapped_column(Text, nullable=True)


# --- Sync protocol ---


class SyncChange(Base):
    __tablename__ = "sync_changes"
    __table_args__ = (
        Index("ix_sync_changes_profile_sequence", "profile_id", "sequence"),
    )

    sequence: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    profile_id: Mapped[str] = mapped_column(String(36), index=True)
    entity_type: Mapped[str] = mapped_column(String(64))
    entity_id: Mapped[str] = mapped_column(String(36))
    operation: Mapped[str] = mapped_column(String(16))
    revision: Mapped[int] = mapped_column(Integer)
    changed_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    payload_json: Mapped[str] = mapped_column(Text)


class AppliedMutation(Base):
    __tablename__ = "applied_mutations"
    __table_args__ = (
        Index("ix_applied_mutations_profile", "profile_id"),
    )

    mutation_id: Mapped[str] = mapped_column(String(36), primary_key=True)
    profile_id: Mapped[str] = mapped_column(String(36))
    entity_type: Mapped[str] = mapped_column(String(64))
    entity_id: Mapped[str] = mapped_column(String(36))
    operation: Mapped[str] = mapped_column(String(16))
    result_status: Mapped[str] = mapped_column(String(32))
    server_revision: Mapped[Optional[int]] = mapped_column(Integer, nullable=True)
    sync_sequence: Mapped[Optional[int]] = mapped_column(Integer, nullable=True)
    applied_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
