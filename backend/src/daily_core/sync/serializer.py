"""Serialize Daily Core entities for sync payloads."""

from __future__ import annotations

import json
from datetime import date, datetime
from typing import Any

from sqlalchemy import select
from sqlalchemy.orm import Session

from backend.src.daily_core.models import (
    Exercise,
    ExerciseVideo,
    Food,
    FoodServing,
    Recipe,
    RecipeIngredient,
    SavedMeal,
    SavedMealItem,
    WorkoutSession,
    WorkoutSessionExercise,
    WorkoutSet,
)


def _json_default(obj: Any) -> Any:
    if isinstance(obj, (datetime, date)):
        return obj.isoformat()
    raise TypeError(f"Not JSON serializable: {type(obj)}")


def dumps_payload(payload: dict) -> str:
    return json.dumps(payload, default=_json_default, separators=(",", ":"))


def loads_payload(raw: str) -> dict:
    return json.loads(raw)


def _base_fields(entity: Any) -> dict:
    data = {
        "id": entity.id,
        "profile_id": entity.profile_id,
        "created_at": entity.created_at,
        "updated_at": entity.updated_at,
        "deleted_at": entity.deleted_at,
        "revision": entity.revision,
    }
    return data


def serialize_entity(session: Session, entity_type: str, entity: Any) -> dict:
    if entity_type == "habit":
        return {
            **_base_fields(entity),
            "name": entity.name,
            "description": entity.description,
            "measurement_type": entity.measurement_type,
            "target_value": entity.target_value,
            "unit": entity.unit,
            "status": entity.status,
            "start_date": entity.start_date,
            "end_date": entity.end_date,
            "schedule_type": entity.schedule_type,
            "schedule_config": entity.schedule_config or {},
            "timezone": entity.timezone,
        }
    if entity_type == "habit_entry":
        return {
            **_base_fields(entity),
            "habit_id": entity.habit_id,
            "log_date": entity.log_date,
            "event_at": entity.event_at,
            "value": entity.value,
            "notes": entity.notes,
            "timezone": entity.timezone,
        }
    if entity_type == "food":
        servings = session.scalars(
            select(FoodServing).where(FoodServing.food_id == entity.id)
        ).all()
        return {
            **_base_fields(entity),
            "name": entity.name,
            "brand": entity.brand,
            "barcode": entity.barcode,
            "provider_name": entity.provider_name,
            "provider_record_id": entity.provider_record_id,
            "source": entity.source,
            "energy_kcal": entity.energy_kcal,
            "protein_g": entity.protein_g,
            "carbohydrate_g": entity.carbohydrate_g,
            "fat_g": entity.fat_g,
            "fiber_g": entity.fiber_g,
            "sugar_g": entity.sugar_g,
            "sodium_mg": entity.sodium_mg,
            "extra_nutrients": entity.extra_nutrients,
            "servings": [
                {
                    "id": s.id,
                    "label": s.label,
                    "amount": s.amount,
                    "unit": s.unit,
                    "grams_equivalent": s.grams_equivalent,
                }
                for s in servings
            ],
        }
    if entity_type == "food_diary_entry":
        return {
            **_base_fields(entity),
            "logged_at": entity.logged_at,
            "log_date": entity.log_date,
            "timezone": entity.timezone,
            "meal_category": entity.meal_category,
            "serving_amount": entity.serving_amount,
            "serving_unit": entity.serving_unit,
            "food_id": entity.food_id,
            "food_name_snapshot": entity.food_name_snapshot,
            "nutrient_snapshot": entity.nutrient_snapshot or {},
            "notes": entity.notes,
        }
    if entity_type == "recipe":
        ingredients = session.scalars(
            select(RecipeIngredient)
            .where(RecipeIngredient.recipe_id == entity.id)
            .order_by(RecipeIngredient.order_index)
        ).all()
        return {
            **_base_fields(entity),
            "name": entity.name,
            "servings_yield": entity.servings_yield,
            "notes": entity.notes,
            "ingredients": [
                {
                    "id": i.id,
                    "food_id": i.food_id,
                    "food_name": i.food_name,
                    "serving_amount": i.serving_amount,
                    "serving_unit": i.serving_unit,
                    "nutrient_snapshot": i.nutrient_snapshot or {},
                    "order_index": i.order_index,
                }
                for i in ingredients
            ],
        }
    if entity_type == "saved_meal":
        items = session.scalars(
            select(SavedMealItem)
            .where(SavedMealItem.saved_meal_id == entity.id)
            .order_by(SavedMealItem.order_index)
        ).all()
        return {
            **_base_fields(entity),
            "name": entity.name,
            "notes": entity.notes,
            "items": [
                {
                    "id": i.id,
                    "food_id": i.food_id,
                    "food_name": i.food_name,
                    "serving_amount": i.serving_amount,
                    "serving_unit": i.serving_unit,
                    "nutrient_snapshot": i.nutrient_snapshot or {},
                    "order_index": i.order_index,
                }
                for i in items
            ],
        }
    if entity_type == "fast_session":
        return {
            **_base_fields(entity),
            "started_at": entity.started_at,
            "ended_at": entity.ended_at,
            "target_duration_seconds": entity.target_duration_seconds,
            "preset_label": entity.preset_label,
            "log_date": entity.log_date,
            "timezone": entity.timezone,
            "notes": entity.notes,
        }
    if entity_type == "weight_entry":
        return {
            **_base_fields(entity),
            "measured_at": entity.measured_at,
            "log_date": entity.log_date,
            "timezone": entity.timezone,
            "weight_kg": entity.weight_kg,
            "input_unit": entity.input_unit,
            "source": entity.source,
            "notes": entity.notes,
        }
    if entity_type == "body_measurement":
        return {
            **_base_fields(entity),
            "measured_at": entity.measured_at,
            "log_date": entity.log_date,
            "timezone": entity.timezone,
            "measurement_type": entity.measurement_type,
            "value": entity.value,
            "unit": entity.unit,
            "source": entity.source,
            "notes": entity.notes,
        }
    if entity_type == "exercise":
        videos = session.scalars(
            select(ExerciseVideo).where(ExerciseVideo.exercise_id == entity.id)
        ).all()
        return {
            **_base_fields(entity),
            "name": entity.name,
            "exercise_type": entity.exercise_type,
            "movement_pattern": entity.movement_pattern,
            "equipment": entity.equipment,
            "muscle_groups": entity.muscle_groups,
            "instructions": entity.instructions,
            "is_bodyweight": entity.is_bodyweight,
            "status": entity.status,
            "videos": [
                {
                    "id": v.id,
                    "url": v.url,
                    "provider_type": v.provider_type,
                    "title": v.title,
                    "creator": v.creator,
                    "start_offset_seconds": v.start_offset_seconds,
                    "notes": v.notes,
                }
                for v in videos
            ],
        }
    if entity_type == "workout_session":
        session_exercises = session.scalars(
            select(WorkoutSessionExercise)
            .where(WorkoutSessionExercise.session_id == entity.id)
            .order_by(WorkoutSessionExercise.order_index)
        ).all()
        exercises_out = []
        for se in session_exercises:
            sets = session.scalars(
                select(WorkoutSet)
                .where(WorkoutSet.session_exercise_id == se.id)
                .order_by(WorkoutSet.order_index)
            ).all()
            exercises_out.append(
                {
                    "id": se.id,
                    "exercise_id": se.exercise_id,
                    "exercise_name": se.exercise_name,
                    "order_index": se.order_index,
                    "notes": se.notes,
                    "sets": [
                        {
                            "id": s.id,
                            "order_index": s.order_index,
                            "reps": s.reps,
                            "load_kg": s.load_kg,
                            "duration_seconds": s.duration_seconds,
                            "distance_m": s.distance_m,
                            "rpe": s.rpe,
                            "rir": s.rir,
                            "rest_seconds": s.rest_seconds,
                            "notes": s.notes,
                        }
                        for s in sets
                    ],
                }
            )
        return {
            **_base_fields(entity),
            "started_at": entity.started_at,
            "ended_at": entity.ended_at,
            "log_date": entity.log_date,
            "timezone": entity.timezone,
            "title": entity.title,
            "session_type": entity.session_type,
            "notes": entity.notes,
            "rpe": entity.rpe,
            "status": entity.status,
            "exercises": exercises_out,
        }
    raise ValueError(f"Unknown entity_type: {entity_type}")


def load_entity_by_type(session: Session, entity_type: str, entity_id: str) -> Any | None:
    from backend.src.daily_core.models import (
        BodyMeasurementEntry,
        FastSession,
        Food,
        FoodDiaryEntry,
        Habit,
        HabitEntry,
        Recipe,
        SavedMeal,
        WeightEntry,
    )

    mapping = {
        "habit": Habit,
        "habit_entry": HabitEntry,
        "food": Food,
        "food_diary_entry": FoodDiaryEntry,
        "recipe": Recipe,
        "saved_meal": SavedMeal,
        "fast_session": FastSession,
        "weight_entry": WeightEntry,
        "body_measurement": BodyMeasurementEntry,
        "exercise": Exercise,
        "workout_session": WorkoutSession,
    }
    model = mapping.get(entity_type)
    if model is None:
        return None
    return session.get(model, entity_id)
