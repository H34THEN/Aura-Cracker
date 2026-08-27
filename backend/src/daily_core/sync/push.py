"""Apply client push mutations with idempotency and revision checks."""

from __future__ import annotations

from datetime import date, datetime
from typing import Any, Optional

from sqlalchemy import delete, select
from sqlalchemy.orm import Session

from backend.src.daily_core.base import apply_sync_create, apply_sync_update, new_uuid, soft_delete
from backend.src.daily_core.exceptions import RevisionConflictError, ValidationError
from backend.src.daily_core.models import (
    BodyMeasurementEntry,
    Exercise,
    ExerciseVideo,
    FastSession,
    Food,
    FoodDiaryEntry,
    FoodServing,
    Habit,
    HabitEntry,
    Recipe,
    RecipeIngredient,
    SavedMeal,
    SavedMealItem,
    WeightEntry,
    WorkoutSession,
    WorkoutSessionExercise,
    WorkoutSet,
)
from backend.src.daily_core.sync.change_log import record_change
from backend.src.daily_core.sync.models import AppliedMutation
from backend.src.daily_core.sync.serializer import load_entity_by_type
from backend.src.daily_core.time_utils import ensure_utc, utc_now
from backend.src.daily_core.units import normalize_weight


def _parse_date(val: str | date) -> date:
    if isinstance(val, date):
        return val
    return date.fromisoformat(str(val))


def _parse_dt(val: str | datetime | None) -> datetime | None:
    if val is None:
        return None
    if isinstance(val, datetime):
        return ensure_utc(val)
    return ensure_utc(datetime.fromisoformat(str(val).replace("Z", "+00:00")))


def get_applied_mutation(session: Session, mutation_id: str) -> AppliedMutation | None:
    return session.get(AppliedMutation, mutation_id)


def store_applied_mutation(
    session: Session,
    *,
    mutation_id: str,
    profile_id: str,
    entity_type: str,
    entity_id: str,
    operation: str,
    result_status: str,
    server_revision: int | None,
    sync_sequence: int | None,
) -> AppliedMutation:
    row = AppliedMutation(
        mutation_id=mutation_id,
        profile_id=profile_id,
        entity_type=entity_type,
        entity_id=entity_id,
        operation=operation,
        result_status=result_status,
        server_revision=server_revision,
        sync_sequence=sync_sequence,
        applied_at=utc_now(),
    )
    session.add(row)
    return row


def apply_push_mutation(
    session: Session,
    *,
    profile_id: str,
    mutation_id: str,
    entity_type: str,
    entity_id: str,
    operation: str,
    base_revision: int | None,
    payload: dict,
) -> tuple[str, int | None, int | None]:
    """Returns (status, server_revision, sync_sequence)."""
    existing = get_applied_mutation(session, mutation_id)
    if existing:
        return existing.result_status, existing.server_revision, existing.sync_sequence

    if operation == "delete":
        entity = load_entity_by_type(session, entity_type, entity_id)
        if entity is None:
            store_applied_mutation(
                session,
                mutation_id=mutation_id,
                profile_id=profile_id,
                entity_type=entity_type,
                entity_id=entity_id,
                operation=operation,
                result_status="not_found",
                server_revision=None,
                sync_sequence=None,
            )
            return "not_found", None, None
        soft_delete(entity, expected_revision=base_revision)
        seq = record_change(
            session,
            profile_id=profile_id,
            entity_type=entity_type,
            entity=entity,
            operation="delete",
        )
        store_applied_mutation(
            session,
            mutation_id=mutation_id,
            profile_id=profile_id,
            entity_type=entity_type,
            entity_id=entity_id,
            operation=operation,
            result_status="applied",
            server_revision=entity.revision,
            sync_sequence=seq,
        )
        return "applied", entity.revision, seq

    if operation in {"create", "update"}:
        entity = _upsert_entity(
            session,
            profile_id=profile_id,
            entity_type=entity_type,
            entity_id=entity_id,
            operation=operation,
            base_revision=base_revision,
            payload=payload,
        )
        op = "create" if operation == "create" else "update"
        seq = record_change(
            session,
            profile_id=profile_id,
            entity_type=entity_type,
            entity=entity,
            operation=op,
        )
        store_applied_mutation(
            session,
            mutation_id=mutation_id,
            profile_id=profile_id,
            entity_type=entity_type,
            entity_id=entity_id,
            operation=operation,
            result_status="applied",
            server_revision=entity.revision,
            sync_sequence=seq,
        )
        return "applied", entity.revision, seq

    store_applied_mutation(
        session,
        mutation_id=mutation_id,
        profile_id=profile_id,
        entity_type=entity_type,
        entity_id=entity_id,
        operation=operation,
        result_status="invalid",
        server_revision=None,
        sync_sequence=None,
    )
    return "invalid", None, None


def _upsert_entity(
    session: Session,
    *,
    profile_id: str,
    entity_type: str,
    entity_id: str,
    operation: str,
    base_revision: int | None,
    payload: dict,
) -> Any:
    entity = load_entity_by_type(session, entity_type, entity_id)
    if operation == "create":
        if entity is not None:
            if base_revision is not None and entity.revision != base_revision:
                raise RevisionConflictError(base_revision, entity.revision)
            return _update_entity(session, entity, entity_type, payload, base_revision)
        return _create_entity(session, profile_id, entity_type, entity_id, payload)
    if entity is None:
        raise ValidationError("Entity not found for update")
    return _update_entity(session, entity, entity_type, payload, base_revision)


def _create_entity(
    session: Session, profile_id: str, entity_type: str, entity_id: str, payload: dict
) -> Any:
    if entity_type == "habit":
        e = Habit(
            name=payload["name"],
            description=payload.get("description"),
            measurement_type=payload["measurement_type"],
            target_value=payload.get("target_value"),
            unit=payload.get("unit"),
            status=payload.get("status", "active"),
            start_date=_parse_date(payload["start_date"]),
            end_date=_parse_date(payload["end_date"]) if payload.get("end_date") else None,
            schedule_type=payload["schedule_type"],
            schedule_config=payload.get("schedule_config") or {},
            timezone=payload.get("timezone", "UTC"),
        )
        apply_sync_create(e, profile_id=profile_id, record_id=entity_id)
        session.add(e)
        return e
    if entity_type == "habit_entry":
        e = HabitEntry(
            habit_id=payload["habit_id"],
            log_date=_parse_date(payload["log_date"]),
            event_at=_parse_dt(payload.get("event_at")),
            value=payload.get("value"),
            notes=payload.get("notes"),
            timezone=payload.get("timezone", "UTC"),
        )
        apply_sync_create(e, profile_id=profile_id, record_id=entity_id)
        session.add(e)
        return e
    if entity_type == "food":
        e = Food(
            name=payload["name"],
            brand=payload.get("brand"),
            barcode=payload.get("barcode"),
            provider_name=payload.get("provider_name"),
            provider_record_id=payload.get("provider_record_id"),
            source=payload.get("source", "manual"),
            energy_kcal=payload.get("energy_kcal"),
            protein_g=payload.get("protein_g"),
            carbohydrate_g=payload.get("carbohydrate_g"),
            fat_g=payload.get("fat_g"),
            fiber_g=payload.get("fiber_g"),
            sugar_g=payload.get("sugar_g"),
            sodium_mg=payload.get("sodium_mg"),
            extra_nutrients=payload.get("extra_nutrients"),
        )
        apply_sync_create(e, profile_id=profile_id, record_id=entity_id)
        session.add(e)
        session.flush()
        for s in payload.get("servings") or []:
            session.add(
                FoodServing(
                    id=s.get("id") or new_uuid(),
                    food_id=e.id,
                    label=s["label"],
                    amount=s["amount"],
                    unit=s["unit"],
                    grams_equivalent=s.get("grams_equivalent"),
                )
            )
        return e
    if entity_type == "food_diary_entry":
        e = FoodDiaryEntry(
            logged_at=_parse_dt(payload["logged_at"]),
            log_date=_parse_date(payload["log_date"]),
            timezone=payload["timezone"],
            meal_category=payload.get("meal_category"),
            serving_amount=payload["serving_amount"],
            serving_unit=payload["serving_unit"],
            food_id=payload.get("food_id"),
            food_name_snapshot=payload["food_name_snapshot"],
            nutrient_snapshot=payload.get("nutrient_snapshot") or {},
            notes=payload.get("notes"),
        )
        apply_sync_create(e, profile_id=profile_id, record_id=entity_id)
        session.add(e)
        return e
    if entity_type == "fast_session":
        e = FastSession(
            started_at=_parse_dt(payload["started_at"]),
            ended_at=_parse_dt(payload.get("ended_at")),
            target_duration_seconds=payload.get("target_duration_seconds"),
            preset_label=payload.get("preset_label"),
            log_date=_parse_date(payload["log_date"]),
            timezone=payload["timezone"],
            notes=payload.get("notes"),
        )
        apply_sync_create(e, profile_id=profile_id, record_id=entity_id)
        session.add(e)
        return e
    if entity_type == "weight_entry":
        weight_kg = payload.get("weight_kg")
        if weight_kg is None and "weight" in payload:
            weight_kg = normalize_weight(payload["weight"], payload.get("unit", "kg"))
        e = WeightEntry(
            measured_at=_parse_dt(payload["measured_at"]),
            log_date=_parse_date(payload["log_date"]),
            timezone=payload["timezone"],
            weight_kg=float(weight_kg),
            input_unit=payload.get("input_unit"),
            source=payload.get("source", "manual"),
            notes=payload.get("notes"),
        )
        apply_sync_create(e, profile_id=profile_id, record_id=entity_id)
        session.add(e)
        return e
    if entity_type == "body_measurement":
        e = BodyMeasurementEntry(
            measured_at=_parse_dt(payload["measured_at"]),
            log_date=_parse_date(payload["log_date"]),
            timezone=payload["timezone"],
            measurement_type=payload["measurement_type"],
            value=payload["value"],
            unit=payload["unit"],
            source=payload.get("source", "manual"),
            notes=payload.get("notes"),
        )
        apply_sync_create(e, profile_id=profile_id, record_id=entity_id)
        session.add(e)
        return e
    if entity_type == "recipe":
        e = Recipe(
            name=payload["name"],
            servings_yield=payload.get("servings_yield", 1.0),
            notes=payload.get("notes"),
        )
        apply_sync_create(e, profile_id=profile_id, record_id=entity_id)
        session.add(e)
        session.flush()
        _replace_recipe_ingredients(session, e.id, payload.get("ingredients") or [])
        return e
    if entity_type == "saved_meal":
        e = SavedMeal(name=payload["name"], notes=payload.get("notes"))
        apply_sync_create(e, profile_id=profile_id, record_id=entity_id)
        session.add(e)
        session.flush()
        _replace_saved_meal_items(session, e.id, payload.get("items") or [])
        return e
    if entity_type == "exercise":
        e = Exercise(
            name=payload["name"],
            exercise_type=payload["exercise_type"],
            movement_pattern=payload.get("movement_pattern"),
            equipment=payload.get("equipment"),
            muscle_groups=payload.get("muscle_groups"),
            instructions=payload.get("instructions"),
            is_bodyweight=payload.get("is_bodyweight", False),
            status=payload.get("status", "active"),
        )
        apply_sync_create(e, profile_id=profile_id, record_id=entity_id)
        session.add(e)
        session.flush()
        session.execute(delete(ExerciseVideo).where(ExerciseVideo.exercise_id == e.id))
        for v in payload.get("videos") or []:
            session.add(
                ExerciseVideo(
                    id=v.get("id") or new_uuid(),
                    exercise_id=e.id,
                    url=v["url"],
                    provider_type=v.get("provider_type", "url"),
                    title=v.get("title"),
                    creator=v.get("creator"),
                    start_offset_seconds=v.get("start_offset_seconds"),
                    notes=v.get("notes"),
                )
            )
        return e
    if entity_type == "workout_session":
        e = WorkoutSession(
            started_at=_parse_dt(payload["started_at"]),
            ended_at=_parse_dt(payload.get("ended_at")),
            log_date=_parse_date(payload["log_date"]),
            timezone=payload["timezone"],
            title=payload.get("title"),
            session_type=payload.get("session_type", "other"),
            notes=payload.get("notes"),
            rpe=payload.get("rpe"),
            status=payload.get("status", "in_progress"),
        )
        apply_sync_create(e, profile_id=profile_id, record_id=entity_id)
        session.add(e)
        session.flush()
        _replace_workout_exercises(session, e.id, payload.get("exercises") or [])
        return e
    raise ValidationError(f"Unsupported entity_type: {entity_type}")


def _update_entity(
    session: Session, entity: Any, entity_type: str, payload: dict, base_revision: int | None
) -> Any:
    if entity_type == "habit":
        apply_sync_update(
            entity,
            expected_revision=base_revision,
            updates={
                k: payload[k]
                for k in (
                    "name",
                    "description",
                    "target_value",
                    "unit",
                    "status",
                    "schedule_type",
                    "schedule_config",
                    "timezone",
                )
                if k in payload
            },
        )
        if "end_date" in payload:
            entity.end_date = (
                _parse_date(payload["end_date"]) if payload["end_date"] else None
            )
        return entity
    if entity_type == "habit_entry":
        apply_sync_update(
            entity,
            expected_revision=base_revision,
            updates={
                k: payload[k]
                for k in ("value", "notes", "event_at")
                if k in payload
            },
        )
        return entity
    if entity_type == "food_diary_entry":
        apply_sync_update(
            entity,
            expected_revision=base_revision,
            updates={
                k: payload[k]
                for k in ("serving_amount", "meal_category", "notes")
                if k in payload
            },
        )
        return entity
    if entity_type == "fast_session":
        updates = {k: payload[k] for k in ("notes",) if k in payload}
        if "started_at" in payload:
            updates["started_at"] = _parse_dt(payload["started_at"])
        if "ended_at" in payload:
            updates["ended_at"] = _parse_dt(payload["ended_at"])
        apply_sync_update(entity, expected_revision=base_revision, updates=updates)
        return entity
    if entity_type == "weight_entry":
        updates = {}
        if "weight_kg" in payload:
            updates["weight_kg"] = payload["weight_kg"]
        elif "weight" in payload:
            updates["weight_kg"] = normalize_weight(
                payload["weight"], payload.get("unit", "kg")
            )
        if "notes" in payload:
            updates["notes"] = payload["notes"]
        apply_sync_update(entity, expected_revision=base_revision, updates=updates)
        return entity
    if entity_type in {"recipe", "saved_meal", "exercise", "workout_session"}:
        apply_sync_update(
            entity,
            expected_revision=base_revision,
            updates={
                k: payload[k]
                for k in ("name", "notes", "servings_yield", "status", "title", "session_type", "rpe")
                if k in payload and hasattr(entity, k)
            },
        )
        if entity_type == "recipe":
            _replace_recipe_ingredients(session, entity.id, payload.get("ingredients") or [])
        elif entity_type == "saved_meal":
            _replace_saved_meal_items(session, entity.id, payload.get("items") or [])
        elif entity_type == "exercise":
            session.execute(delete(ExerciseVideo).where(ExerciseVideo.exercise_id == entity.id))
            for v in payload.get("videos") or []:
                session.add(
                    ExerciseVideo(
                        id=v.get("id") or new_uuid(),
                        exercise_id=entity.id,
                        url=v["url"],
                        provider_type=v.get("provider_type", "url"),
                        title=v.get("title"),
                        creator=v.get("creator"),
                        start_offset_seconds=v.get("start_offset_seconds"),
                        notes=v.get("notes"),
                    )
                )
        elif entity_type == "workout_session":
            if "ended_at" in payload:
                entity.ended_at = _parse_dt(payload["ended_at"])
            if "status" in payload:
                entity.status = payload["status"]
            _replace_workout_exercises(session, entity.id, payload.get("exercises") or [])
        return entity
    if entity_type == "food":
        apply_sync_update(
            entity,
            expected_revision=base_revision,
            updates={
                k: payload[k]
                for k in (
                    "name",
                    "brand",
                    "energy_kcal",
                    "protein_g",
                    "carbohydrate_g",
                    "fat_g",
                    "fiber_g",
                    "sugar_g",
                    "sodium_mg",
                    "extra_nutrients",
                )
                if k in payload
            },
        )
        return entity
    raise ValidationError(f"Update not supported for entity_type: {entity_type}")


def _replace_recipe_ingredients(session: Session, recipe_id: str, ingredients: list) -> None:
    session.execute(delete(RecipeIngredient).where(RecipeIngredient.recipe_id == recipe_id))
    for idx, ing in enumerate(ingredients):
        session.add(
            RecipeIngredient(
                id=ing.get("id") or new_uuid(),
                recipe_id=recipe_id,
                food_id=ing.get("food_id"),
                food_name=ing["food_name"],
                serving_amount=ing["serving_amount"],
                serving_unit=ing["serving_unit"],
                nutrient_snapshot=ing.get("nutrient_snapshot") or {},
                order_index=ing.get("order_index", idx),
            )
        )


def _replace_saved_meal_items(session: Session, meal_id: str, items: list) -> None:
    session.execute(delete(SavedMealItem).where(SavedMealItem.saved_meal_id == meal_id))
    for idx, item in enumerate(items):
        session.add(
            SavedMealItem(
                id=item.get("id") or new_uuid(),
                saved_meal_id=meal_id,
                food_id=item.get("food_id"),
                food_name=item["food_name"],
                serving_amount=item["serving_amount"],
                serving_unit=item["serving_unit"],
                nutrient_snapshot=item.get("nutrient_snapshot") or {},
                order_index=item.get("order_index", idx),
            )
        )


def _replace_workout_exercises(session: Session, session_id: str, exercises: list) -> None:
    old = session.scalars(
        select(WorkoutSessionExercise).where(WorkoutSessionExercise.session_id == session_id)
    ).all()
    for se in old:
        session.execute(delete(WorkoutSet).where(WorkoutSet.session_exercise_id == se.id))
    session.execute(
        delete(WorkoutSessionExercise).where(WorkoutSessionExercise.session_id == session_id)
    )
    for ex in exercises:
        se = WorkoutSessionExercise(
            id=ex.get("id") or new_uuid(),
            session_id=session_id,
            exercise_id=ex.get("exercise_id"),
            exercise_name=ex["exercise_name"],
            order_index=ex.get("order_index", 0),
            notes=ex.get("notes"),
        )
        session.add(se)
        session.flush()
        for s in ex.get("sets") or []:
            session.add(
                WorkoutSet(
                    id=s.get("id") or new_uuid(),
                    session_exercise_id=se.id,
                    order_index=s.get("order_index", 0),
                    reps=s.get("reps"),
                    load_kg=s.get("load_kg"),
                    duration_seconds=s.get("duration_seconds"),
                    distance_m=s.get("distance_m"),
                    rpe=s.get("rpe"),
                    rir=s.get("rir"),
                    rest_seconds=s.get("rest_seconds"),
                    notes=s.get("notes"),
                )
            )
