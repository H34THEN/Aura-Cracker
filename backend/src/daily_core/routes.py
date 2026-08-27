"""Daily Core `/api/v1` route handlers."""

from __future__ import annotations

import logging
from datetime import date, datetime, timedelta
from typing import Optional

from fastapi import APIRouter, Depends, Query
from fastapi.responses import JSONResponse
from sqlalchemy import select
from sqlalchemy.orm import Session

from backend.src.daily_core.base import (
    apply_sync_create,
    apply_sync_update,
    get_or_404,
    new_uuid,
    soft_delete,
)
from backend.src.daily_core.deps import get_current_profile
from backend.src.daily_core.sync.hooks import mark_sync
from backend.src.daily_core.exceptions import (
    ActiveFastConflictError,
    DailyCoreError,
    NotFoundError,
    ValidationError,
)
from backend.src.daily_core.habit_utils import habit_completion_status, is_habit_due_on
from backend.src.daily_core.models import (
    Exercise,
    ExerciseVideo,
    FastSession,
    Food,
    FoodDiaryEntry,
    FoodServing,
    Habit,
    HabitEntry,
    Profile,
    Recipe,
    RecipeIngredient,
    SavedMeal,
    SavedMealItem,
    WeightEntry,
    WorkoutSession,
    WorkoutSessionExercise,
    WorkoutSet,
)
from backend.src.daily_core.nutrition_utils import (
    nutrients_from_food,
    scale_snapshot,
    sum_snapshots,
)
from backend.src.daily_core.schemas import (
    DailySummaryResponse,
    ErrorResponse,
    ExerciseCreate,
    ExerciseResponse,
    ExerciseUpdate,
    FastEnd,
    FastSessionResponse,
    FastStart,
    FastUpdate,
    FoodCreate,
    FoodDiaryEntryCreate,
    FoodDiaryEntryResponse,
    FoodDiaryEntryUpdate,
    FoodResponse,
    FoodServingCreate,
    FoodUpdate,
    HabitCreate,
    HabitDailyStatus,
    HabitEntryCreate,
    HabitEntryResponse,
    HabitEntryUpdate,
    HabitResponse,
    HabitUpdate,
    NutritionDailyTotals,
    ProfileResponse,
    RecipeCreate,
    RecipeResponse,
    SavedMealCreate,
    SavedMealResponse,
    WeightEntryCreate,
    WeightEntryResponse,
    WeightEntryUpdate,
    WeightTrendResponse,
    WorkoutSessionCreate,
    WorkoutSessionResponse,
)
from backend.src.daily_core.summary import build_daily_summary
from backend.src.daily_core.time_utils import ensure_utc, local_date_for_instant, utc_now
from backend.src.daily_core.units import normalize_weight
from backend.src.database import get_db

logger = logging.getLogger("DailyCore")

router = APIRouter(tags=["daily-core"])


def _error_response(exc: DailyCoreError) -> JSONResponse:
    return JSONResponse(
        status_code=exc.status_code,
        content=ErrorResponse(
            code=exc.code, message=exc.message, details=exc.details
        ).model_dump(),
    )


# --- Profile ---


@router.get("/profiles/primary", response_model=ProfileResponse)
def get_primary_profile_route(profile: Profile = Depends(get_current_profile)):
    return profile


# --- Habits ---


@router.post("/habits", response_model=HabitResponse, status_code=201)
def create_habit(
    body: HabitCreate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    habit = Habit(
        name=body.name,
        description=body.description,
        measurement_type=body.measurement_type,
        target_value=body.target_value,
        unit=body.unit,
        status=body.status,
        start_date=body.start_date,
        end_date=body.end_date,
        schedule_type=body.schedule_type,
        schedule_config=body.schedule_config,
        timezone=body.timezone,
    )
    apply_sync_create(habit, profile_id=profile.id, record_id=body.id)
    db.add(habit)
    mark_sync(db, profile.id, habit, "habit", "create")
    db.commit()
    db.refresh(habit)
    return habit


@router.get("/habits", response_model=list[HabitResponse])
def list_habits(
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
    status: Optional[str] = Query(None),
):
    stmt = select(Habit).where(
        Habit.profile_id == profile.id, Habit.deleted_at.is_(None)
    )
    if status:
        stmt = stmt.where(Habit.status == status)
    return list(db.scalars(stmt.order_by(Habit.name)))


@router.get("/habits/daily/{day}", response_model=list[HabitDailyStatus])
def habits_daily_status(
    day: date,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    habits = db.scalars(
        select(Habit).where(
            Habit.profile_id == profile.id,
            Habit.deleted_at.is_(None),
            Habit.status == "active",
        )
    ).all()
    results: list[HabitDailyStatus] = []
    for habit in habits:
        entries = db.scalars(
            select(HabitEntry).where(
                HabitEntry.habit_id == habit.id,
                HabitEntry.deleted_at.is_(None),
                HabitEntry.log_date == day,
            )
        ).all()
        if habit.schedule_type == "times_per_week":
            iso = day.isocalendar()
            all_entries = db.scalars(
                select(HabitEntry).where(
                    HabitEntry.habit_id == habit.id,
                    HabitEntry.deleted_at.is_(None),
                )
            ).all()
            week_entries = [
                e
                for e in all_entries
                if e.log_date.isocalendar()[:2] == (iso.year, iso.week)
            ]
            status = habit_completion_status(habit, day, week_entries)
        else:
            status = habit_completion_status(habit, day, list(entries))
        results.append(HabitDailyStatus(**status))
    return results


@router.get("/habits/{habit_id}", response_model=HabitResponse)
def get_habit(
    habit_id: str,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    return get_or_404(db, Habit, habit_id, profile_id=profile.id)


@router.patch("/habits/{habit_id}", response_model=HabitResponse)
def update_habit(
    habit_id: str,
    body: HabitUpdate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    habit = get_or_404(db, Habit, habit_id, profile_id=profile.id)
    updates = body.model_dump(exclude={"revision"}, exclude_none=True)
    apply_sync_update(habit, expected_revision=body.revision, updates=updates)
    mark_sync(db, profile.id, habit, "habit", "update")
    db.commit()
    db.refresh(habit)
    return habit


@router.post("/habits/{habit_id}/archive", response_model=HabitResponse)
def archive_habit(
    habit_id: str,
    revision: int = Query(...),
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    habit = get_or_404(db, Habit, habit_id, profile_id=profile.id)
    apply_sync_update(
        habit, expected_revision=revision, updates={"status": "archived"}
    )
    mark_sync(db, profile.id, habit, "habit", "update")
    db.commit()
    db.refresh(habit)
    return habit


@router.post("/habits/{habit_id}/entries", response_model=HabitEntryResponse, status_code=201)
def create_habit_entry(
    habit_id: str,
    body: HabitEntryCreate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    get_or_404(db, Habit, habit_id, profile_id=profile.id)
    entry = HabitEntry(
        habit_id=habit_id,
        log_date=body.log_date,
        event_at=body.event_at,
        value=body.value,
        notes=body.notes,
        timezone=body.timezone,
    )
    apply_sync_create(entry, profile_id=profile.id, record_id=body.id)
    db.add(entry)
    mark_sync(db, profile.id, entry, "habit_entry", "create")
    db.commit()
    db.refresh(entry)
    return entry


@router.get("/habits/{habit_id}/entries", response_model=list[HabitEntryResponse])
def list_habit_entries(
    habit_id: str,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
    from_date: Optional[date] = Query(None, alias="from"),
    to_date: Optional[date] = Query(None, alias="to"),
):
    get_or_404(db, Habit, habit_id, profile_id=profile.id)
    stmt = select(HabitEntry).where(
        HabitEntry.habit_id == habit_id,
        HabitEntry.profile_id == profile.id,
        HabitEntry.deleted_at.is_(None),
    )
    if from_date:
        stmt = stmt.where(HabitEntry.log_date >= from_date)
    if to_date:
        stmt = stmt.where(HabitEntry.log_date <= to_date)
    return list(db.scalars(stmt.order_by(HabitEntry.log_date)))


@router.patch("/habits/entries/{entry_id}", response_model=HabitEntryResponse)
def update_habit_entry(
    entry_id: str,
    body: HabitEntryUpdate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    entry = get_or_404(db, HabitEntry, entry_id, profile_id=profile.id)
    updates = body.model_dump(exclude={"revision"}, exclude_none=True)
    apply_sync_update(entry, expected_revision=body.revision, updates=updates)
    mark_sync(db, profile.id, entry, "habit_entry", "update")
    db.commit()
    db.refresh(entry)
    return entry


@router.delete("/habits/entries/{entry_id}", status_code=204)
def delete_habit_entry(
    entry_id: str,
    revision: int = Query(...),
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    entry = get_or_404(db, HabitEntry, entry_id, profile_id=profile.id)
    soft_delete(entry, expected_revision=revision)
    mark_sync(db, profile.id, entry, "habit_entry", "delete")
    db.commit()
    return None


# --- Nutrition ---


def _food_to_response(db: Session, food: Food) -> FoodResponse:
    servings = db.scalars(
        select(FoodServing).where(FoodServing.food_id == food.id)
    ).all()
    data = FoodResponse.model_validate(food)
    data.servings = list(servings)  # type: ignore[assignment]
    return data


@router.post("/foods", response_model=FoodResponse, status_code=201)
def create_food(
    body: FoodCreate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    extra = None
    if body.extra_nutrients:
        extra = {
            k: v.model_dump() if hasattr(v, "model_dump") else v
            for k, v in body.extra_nutrients.items()
        }
    food = Food(
        name=body.name,
        brand=body.brand,
        barcode=body.barcode,
        provider_name=body.provider_name,
        provider_record_id=body.provider_record_id,
        source=body.source,
        energy_kcal=body.energy_kcal,
        protein_g=body.protein_g,
        carbohydrate_g=body.carbohydrate_g,
        fat_g=body.fat_g,
        fiber_g=body.fiber_g,
        sugar_g=body.sugar_g,
        sodium_mg=body.sodium_mg,
        extra_nutrients=extra,
    )
    apply_sync_create(food, profile_id=profile.id, record_id=body.id)
    db.add(food)
    mark_sync(db, profile.id, food, "food", "create")
    db.commit()
    db.refresh(food)
    return _food_to_response(db, food)


@router.get("/foods", response_model=list[FoodResponse])
def list_foods(
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
    q: Optional[str] = Query(None),
):
    stmt = select(Food).where(
        Food.profile_id == profile.id, Food.deleted_at.is_(None)
    )
    if q:
        stmt = stmt.where(Food.name.ilike(f"%{q}%"))
    foods = db.scalars(stmt.order_by(Food.name)).all()
    return [_food_to_response(db, f) for f in foods]


@router.get("/foods/{food_id}", response_model=FoodResponse)
def get_food(
    food_id: str,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    food = get_or_404(db, Food, food_id, profile_id=profile.id)
    return _food_to_response(db, food)


@router.patch("/foods/{food_id}", response_model=FoodResponse)
def update_food(
    food_id: str,
    body: FoodUpdate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    food = get_or_404(db, Food, food_id, profile_id=profile.id)
    updates = body.model_dump(exclude={"revision"}, exclude_none=True)
    apply_sync_update(food, expected_revision=body.revision, updates=updates)
    mark_sync(db, profile.id, food, "food", "update")
    db.commit()
    db.refresh(food)
    return _food_to_response(db, food)


@router.delete("/foods/{food_id}", status_code=204)
def delete_food(
    food_id: str,
    revision: int = Query(...),
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    food = get_or_404(db, Food, food_id, profile_id=profile.id)
    soft_delete(food, expected_revision=revision)
    mark_sync(db, profile.id, food, "food", "delete")
    db.commit()
    return None


@router.post("/foods/{food_id}/servings", status_code=201)
def add_food_serving(
    food_id: str,
    body: FoodServingCreate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    get_or_404(db, Food, food_id, profile_id=profile.id)
    serving = FoodServing(
        id=body.id or new_uuid(),
        food_id=food_id,
        label=body.label,
        amount=body.amount,
        unit=body.unit,
        grams_equivalent=body.grams_equivalent,
    )
    db.add(serving)
    db.commit()
    return serving


@router.post("/food-diary", response_model=FoodDiaryEntryResponse, status_code=201)
def create_food_diary_entry(
    body: FoodDiaryEntryCreate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    snapshot = body.nutrient_snapshot
    food_name = body.food_name_snapshot
    if body.food_id:
        food = get_or_404(db, Food, body.food_id, profile_id=profile.id)
        if food_name is None:
            food_name = food.name
        if snapshot is None:
            snapshot = nutrients_from_food(food, serving_multiplier=body.serving_amount)
        elif body.serving_amount != 1.0:
            snapshot = scale_snapshot(snapshot, body.serving_amount)
    if snapshot is None or food_name is None:
        raise ValidationError("food_name_snapshot and nutrient_snapshot required without food_id")
    entry = FoodDiaryEntry(
        logged_at=ensure_utc(body.logged_at),
        log_date=body.log_date,
        timezone=body.timezone,
        meal_category=body.meal_category,
        serving_amount=body.serving_amount,
        serving_unit=body.serving_unit,
        food_id=body.food_id,
        food_name_snapshot=food_name,
        nutrient_snapshot=snapshot,
        notes=body.notes,
    )
    apply_sync_create(entry, profile_id=profile.id, record_id=body.id)
    db.add(entry)
    mark_sync(db, profile.id, entry, "food_diary_entry", "create")
    db.commit()
    db.refresh(entry)
    return entry


@router.get("/food-diary", response_model=list[FoodDiaryEntryResponse])
def list_food_diary(
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
    day: Optional[date] = Query(None),
    from_date: Optional[date] = Query(None, alias="from"),
    to_date: Optional[date] = Query(None, alias="to"),
):
    stmt = select(FoodDiaryEntry).where(
        FoodDiaryEntry.profile_id == profile.id,
        FoodDiaryEntry.deleted_at.is_(None),
    )
    if day:
        stmt = stmt.where(FoodDiaryEntry.log_date == day)
    if from_date:
        stmt = stmt.where(FoodDiaryEntry.log_date >= from_date)
    if to_date:
        stmt = stmt.where(FoodDiaryEntry.log_date <= to_date)
    return list(db.scalars(stmt.order_by(FoodDiaryEntry.logged_at)))


@router.patch("/food-diary/{entry_id}", response_model=FoodDiaryEntryResponse)
def update_food_diary_entry(
    entry_id: str,
    body: FoodDiaryEntryUpdate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    entry = get_or_404(db, FoodDiaryEntry, entry_id, profile_id=profile.id)
    updates = body.model_dump(exclude={"revision"}, exclude_none=True)
    apply_sync_update(entry, expected_revision=body.revision, updates=updates)
    mark_sync(db, profile.id, entry, "food_diary_entry", "update")
    db.commit()
    db.refresh(entry)
    return entry


@router.delete("/food-diary/{entry_id}", status_code=204)
def delete_food_diary_entry(
    entry_id: str,
    revision: int = Query(...),
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    entry = get_or_404(db, FoodDiaryEntry, entry_id, profile_id=profile.id)
    soft_delete(entry, expected_revision=revision)
    mark_sync(db, profile.id, entry, "food_diary_entry", "delete")
    db.commit()
    return None


@router.post("/recipes", response_model=RecipeResponse, status_code=201)
def create_recipe(
    body: RecipeCreate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    recipe = Recipe(
        name=body.name,
        servings_yield=body.servings_yield,
        notes=body.notes,
    )
    apply_sync_create(recipe, profile_id=profile.id, record_id=body.id)
    db.add(recipe)
    db.flush()
    snapshots = []
    for idx, ing in enumerate(body.ingredients):
        snap = ing.nutrient_snapshot
        if snap is None and ing.food_id:
            food = get_or_404(db, Food, ing.food_id, profile_id=profile.id)
            snap = nutrients_from_food(food, serving_multiplier=ing.serving_amount)
        snap = snap or {}
        snapshots.append(snap)
        db.add(
            RecipeIngredient(
                id=ing.id or new_uuid(),
                recipe_id=recipe.id,
                food_id=ing.food_id,
                food_name=ing.food_name,
                serving_amount=ing.serving_amount,
                serving_unit=ing.serving_unit,
                nutrient_snapshot=snap,
                order_index=ing.order_index or idx,
            )
        )
    mark_sync(db, profile.id, recipe, "recipe", "create")
    db.commit()
    db.refresh(recipe)
    return _recipe_response(db, recipe)


def _recipe_response(db: Session, recipe: Recipe) -> RecipeResponse:
    ingredients = db.scalars(
        select(RecipeIngredient)
        .where(RecipeIngredient.recipe_id == recipe.id)
        .order_by(RecipeIngredient.order_index)
    ).all()
    snaps = [i.nutrient_snapshot for i in ingredients]
    totals = sum_snapshots(snaps)
    per_serving = scale_snapshot(totals, 1.0 / max(recipe.servings_yield, 1.0))
    return RecipeResponse(
        id=recipe.id,
        profile_id=recipe.profile_id,
        created_at=recipe.created_at,
        updated_at=recipe.updated_at,
        revision=recipe.revision,
        name=recipe.name,
        servings_yield=recipe.servings_yield,
        notes=recipe.notes,
        ingredients=[
            {
                "id": i.id,
                "food_id": i.food_id,
                "food_name": i.food_name,
                "serving_amount": i.serving_amount,
                "serving_unit": i.serving_unit,
                "nutrient_snapshot": i.nutrient_snapshot,
                "order_index": i.order_index,
            }
            for i in ingredients
        ],
        nutrient_totals=totals,
        per_serving=per_serving,
    )


@router.get("/recipes/{recipe_id}", response_model=RecipeResponse)
def get_recipe(
    recipe_id: str,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    recipe = get_or_404(db, Recipe, recipe_id, profile_id=profile.id)
    return _recipe_response(db, recipe)


@router.post("/saved-meals", response_model=SavedMealResponse, status_code=201)
def create_saved_meal(
    body: SavedMealCreate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    meal = SavedMeal(name=body.name, notes=body.notes)
    apply_sync_create(meal, profile_id=profile.id, record_id=body.id)
    db.add(meal)
    db.flush()
    snapshots = []
    for idx, item in enumerate(body.items):
        snap = item.nutrient_snapshot
        if snap is None and item.food_id:
            food = get_or_404(db, Food, item.food_id, profile_id=profile.id)
            snap = nutrients_from_food(food, serving_multiplier=item.serving_amount)
        snap = snap or {}
        snapshots.append(snap)
        db.add(
            SavedMealItem(
                id=item.id or new_uuid(),
                saved_meal_id=meal.id,
                food_id=item.food_id,
                food_name=item.food_name,
                serving_amount=item.serving_amount,
                serving_unit=item.serving_unit,
                nutrient_snapshot=snap,
                order_index=item.order_index or idx,
            )
        )
    mark_sync(db, profile.id, meal, "saved_meal", "create")
    db.commit()
    db.refresh(meal)
    return _saved_meal_response(db, meal)


def _saved_meal_response(db: Session, meal: SavedMeal) -> SavedMealResponse:
    items = db.scalars(
        select(SavedMealItem)
        .where(SavedMealItem.saved_meal_id == meal.id)
        .order_by(SavedMealItem.order_index)
    ).all()
    totals = sum_snapshots([i.nutrient_snapshot for i in items])
    return SavedMealResponse(
        id=meal.id,
        profile_id=meal.profile_id,
        created_at=meal.created_at,
        updated_at=meal.updated_at,
        revision=meal.revision,
        name=meal.name,
        notes=meal.notes,
        items=[
            {
                "id": i.id,
                "food_id": i.food_id,
                "food_name": i.food_name,
                "serving_amount": i.serving_amount,
                "serving_unit": i.serving_unit,
                "nutrient_snapshot": i.nutrient_snapshot,
                "order_index": i.order_index,
            }
            for i in items
        ],
        nutrient_totals=totals,
    )


@router.get("/saved-meals/{meal_id}", response_model=SavedMealResponse)
def get_saved_meal(
    meal_id: str,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    meal = get_or_404(db, SavedMeal, meal_id, profile_id=profile.id)
    return _saved_meal_response(db, meal)


@router.get("/nutrition/daily/{day}", response_model=NutritionDailyTotals)
def nutrition_daily_totals(
    day: date,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    entries = db.scalars(
        select(FoodDiaryEntry).where(
            FoodDiaryEntry.profile_id == profile.id,
            FoodDiaryEntry.deleted_at.is_(None),
            FoodDiaryEntry.log_date == day,
        )
    ).all()
    totals = sum_snapshots([e.nutrient_snapshot for e in entries])
    return NutritionDailyTotals(log_date=day, totals=totals, entry_count=len(entries))


# --- Fasting ---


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


@router.post("/fasting/start", response_model=FastSessionResponse, status_code=201)
def start_fast(
    body: FastStart,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    active = db.scalar(
        select(FastSession).where(
            FastSession.profile_id == profile.id,
            FastSession.deleted_at.is_(None),
            FastSession.ended_at.is_(None),
        )
    )
    if active:
        raise ActiveFastConflictError()
    started = ensure_utc(body.started_at or utc_now())
    log_date = local_date_for_instant(started, body.timezone)
    fast = FastSession(
        started_at=started,
        target_duration_seconds=body.target_duration_seconds,
        preset_label=body.preset_label,
        log_date=log_date,
        timezone=body.timezone,
        notes=body.notes,
    )
    apply_sync_create(fast, profile_id=profile.id, record_id=body.id)
    db.add(fast)
    mark_sync(db, profile.id, fast, "fast_session", "create")
    db.commit()
    db.refresh(fast)
    return _fast_response(fast)


@router.post("/fasting/end", response_model=FastSessionResponse)
def end_fast(
    body: FastEnd,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    fast = db.scalar(
        select(FastSession).where(
            FastSession.profile_id == profile.id,
            FastSession.deleted_at.is_(None),
            FastSession.ended_at.is_(None),
        )
    )
    if fast is None:
        raise NotFoundError("No active fast to end")
    ended = ensure_utc(body.ended_at or utc_now())
    if ended < ensure_utc(fast.started_at):
        raise ValidationError("ended_at must be after started_at")
    updates = {"ended_at": ended}
    if body.notes is not None:
        updates["notes"] = body.notes
    apply_sync_update(fast, expected_revision=body.revision, updates=updates)
    mark_sync(db, profile.id, fast, "fast_session", "update")
    db.commit()
    db.refresh(fast)
    return _fast_response(fast)


@router.get("/fasting/current", response_model=Optional[FastSessionResponse])
def current_fast(
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    fast = db.scalar(
        select(FastSession).where(
            FastSession.profile_id == profile.id,
            FastSession.deleted_at.is_(None),
            FastSession.ended_at.is_(None),
        )
    )
    return _fast_response(fast) if fast else None


@router.get("/fasting/history", response_model=list[FastSessionResponse])
def fasting_history(
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
    from_date: Optional[date] = Query(None, alias="from"),
    to_date: Optional[date] = Query(None, alias="to"),
):
    stmt = select(FastSession).where(
        FastSession.profile_id == profile.id,
        FastSession.deleted_at.is_(None),
    )
    if from_date:
        stmt = stmt.where(FastSession.log_date >= from_date)
    if to_date:
        stmt = stmt.where(FastSession.log_date <= to_date)
    rows = db.scalars(stmt.order_by(FastSession.started_at.desc())).all()
    return [_fast_response(r) for r in rows]


@router.patch("/fasting/{fast_id}", response_model=FastSessionResponse)
def update_fast(
    fast_id: str,
    body: FastUpdate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    fast = get_or_404(db, FastSession, fast_id, profile_id=profile.id)
    updates = body.model_dump(exclude={"revision"}, exclude_none=True)
    if "started_at" in updates:
        updates["started_at"] = ensure_utc(updates["started_at"])
    if "ended_at" in updates:
        updates["ended_at"] = ensure_utc(updates["ended_at"])
    start = updates.get("started_at", fast.started_at)
    end = updates.get("ended_at", fast.ended_at)
    if end and ensure_utc(end) < ensure_utc(start):
        raise ValidationError("ended_at must be after started_at")
    apply_sync_update(fast, expected_revision=body.revision, updates=updates)
    mark_sync(db, profile.id, fast, "fast_session", "update")
    db.commit()
    db.refresh(fast)
    return _fast_response(fast)


# --- Weight ---


@router.post("/weight", response_model=WeightEntryResponse, status_code=201)
def create_weight_entry(
    body: WeightEntryCreate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    measured = ensure_utc(body.measured_at)
    log_date = body.log_date or local_date_for_instant(measured, body.timezone)
    weight_kg = normalize_weight(body.weight, body.unit)
    entry = WeightEntry(
        measured_at=measured,
        log_date=log_date,
        timezone=body.timezone,
        weight_kg=weight_kg,
        input_unit=body.unit,
        source=body.source,
        notes=body.notes,
    )
    apply_sync_create(entry, profile_id=profile.id, record_id=body.id)
    db.add(entry)
    mark_sync(db, profile.id, entry, "weight_entry", "create")
    db.commit()
    db.refresh(entry)
    return entry


@router.get("/weight", response_model=list[WeightEntryResponse])
def list_weight_entries(
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
    from_date: Optional[date] = Query(None, alias="from"),
    to_date: Optional[date] = Query(None, alias="to"),
):
    stmt = select(WeightEntry).where(
        WeightEntry.profile_id == profile.id,
        WeightEntry.deleted_at.is_(None),
    )
    if from_date:
        stmt = stmt.where(WeightEntry.log_date >= from_date)
    if to_date:
        stmt = stmt.where(WeightEntry.log_date <= to_date)
    return list(db.scalars(stmt.order_by(WeightEntry.measured_at)))


@router.get("/weight/latest", response_model=Optional[WeightEntryResponse])
def latest_weight(
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    row = db.scalar(
        select(WeightEntry)
        .where(
            WeightEntry.profile_id == profile.id,
            WeightEntry.deleted_at.is_(None),
        )
        .order_by(WeightEntry.measured_at.desc())
        .limit(1)
    )
    return row


@router.get("/weight/trend", response_model=WeightTrendResponse)
def weight_trend(
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    cutoff = date.today() - timedelta(days=6)
    rows = db.scalars(
        select(WeightEntry)
        .where(
            WeightEntry.profile_id == profile.id,
            WeightEntry.deleted_at.is_(None),
            WeightEntry.log_date >= cutoff,
        )
        .order_by(WeightEntry.measured_at)
    ).all()
    latest = db.scalar(
        select(WeightEntry)
        .where(
            WeightEntry.profile_id == profile.id,
            WeightEntry.deleted_at.is_(None),
        )
        .order_by(WeightEntry.measured_at.desc())
        .limit(1)
    )
    avg = None
    if rows:
        avg = round(sum(r.weight_kg for r in rows) / len(rows), 3)
    return WeightTrendResponse(
        latest_kg=latest.weight_kg if latest else None,
        moving_average_7d_kg=avg,
        sample_count=len(rows),
    )


@router.patch("/weight/{entry_id}", response_model=WeightEntryResponse)
def update_weight_entry(
    entry_id: str,
    body: WeightEntryUpdate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    entry = get_or_404(db, WeightEntry, entry_id, profile_id=profile.id)
    updates = body.model_dump(exclude={"revision"}, exclude_none=True)
    if body.weight is not None and body.unit:
        updates["weight_kg"] = normalize_weight(body.weight, body.unit)
        updates["input_unit"] = body.unit
        updates.pop("weight", None)
        updates.pop("unit", None)
    if "measured_at" in updates:
        updates["measured_at"] = ensure_utc(updates["measured_at"])
    apply_sync_update(entry, expected_revision=body.revision, updates=updates)
    mark_sync(db, profile.id, entry, "weight_entry", "update")
    db.commit()
    db.refresh(entry)
    return entry


@router.delete("/weight/{entry_id}", status_code=204)
def delete_weight_entry(
    entry_id: str,
    revision: int = Query(...),
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    entry = get_or_404(db, WeightEntry, entry_id, profile_id=profile.id)
    soft_delete(entry, expected_revision=revision)
    mark_sync(db, profile.id, entry, "weight_entry", "delete")
    db.commit()
    return None


# --- Exercises / workouts ---


@router.post("/exercises", response_model=ExerciseResponse, status_code=201)
def create_exercise(
    body: ExerciseCreate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    exercise = Exercise(
        name=body.name,
        exercise_type=body.exercise_type,
        movement_pattern=body.movement_pattern,
        equipment=body.equipment,
        muscle_groups=body.muscle_groups,
        instructions=body.instructions,
        is_bodyweight=body.is_bodyweight,
        status=body.status,
    )
    apply_sync_create(exercise, profile_id=profile.id, record_id=body.id)
    db.add(exercise)
    db.flush()
    for vid in body.videos:
        db.add(
            ExerciseVideo(
                id=vid.id or new_uuid(),
                exercise_id=exercise.id,
                url=vid.url,
                provider_type=vid.provider_type,
                title=vid.title,
                creator=vid.creator,
                start_offset_seconds=vid.start_offset_seconds,
                notes=vid.notes,
            )
        )
    mark_sync(db, profile.id, exercise, "exercise", "create")
    db.commit()
    db.refresh(exercise)
    return _exercise_response(db, exercise)


def _exercise_response(db: Session, exercise: Exercise) -> ExerciseResponse:
    videos = db.scalars(
        select(ExerciseVideo).where(ExerciseVideo.exercise_id == exercise.id)
    ).all()
    return ExerciseResponse(
        id=exercise.id,
        profile_id=exercise.profile_id,
        created_at=exercise.created_at,
        updated_at=exercise.updated_at,
        revision=exercise.revision,
        name=exercise.name,
        exercise_type=exercise.exercise_type,
        movement_pattern=exercise.movement_pattern,
        equipment=exercise.equipment,
        muscle_groups=exercise.muscle_groups,
        instructions=exercise.instructions,
        is_bodyweight=exercise.is_bodyweight,
        status=exercise.status,
        videos=[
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
    )


@router.get("/exercises", response_model=list[ExerciseResponse])
def list_exercises(
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
    q: Optional[str] = Query(None),
    exercise_type: Optional[str] = Query(None),
):
    stmt = select(Exercise).where(
        Exercise.profile_id == profile.id,
        Exercise.deleted_at.is_(None),
    )
    if q:
        stmt = stmt.where(Exercise.name.ilike(f"%{q}%"))
    if exercise_type:
        stmt = stmt.where(Exercise.exercise_type == exercise_type)
    exercises = db.scalars(stmt.order_by(Exercise.name)).all()
    return [_exercise_response(db, e) for e in exercises]


@router.get("/exercises/{exercise_id}", response_model=ExerciseResponse)
def get_exercise(
    exercise_id: str,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    exercise = get_or_404(db, Exercise, exercise_id, profile_id=profile.id)
    return _exercise_response(db, exercise)


@router.patch("/exercises/{exercise_id}", response_model=ExerciseResponse)
def update_exercise(
    exercise_id: str,
    body: ExerciseUpdate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    exercise = get_or_404(db, Exercise, exercise_id, profile_id=profile.id)
    updates = body.model_dump(exclude={"revision"}, exclude_none=True)
    apply_sync_update(exercise, expected_revision=body.revision, updates=updates)
    mark_sync(db, profile.id, exercise, "exercise", "update")
    db.commit()
    db.refresh(exercise)
    return _exercise_response(db, exercise)


@router.post("/workouts", response_model=WorkoutSessionResponse, status_code=201)
def create_workout(
    body: WorkoutSessionCreate,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    started = ensure_utc(body.started_at or utc_now())
    log_date = body.log_date or local_date_for_instant(started, body.timezone)
    session = WorkoutSession(
        started_at=started,
        log_date=log_date,
        timezone=body.timezone,
        title=body.title,
        session_type=body.session_type,
        notes=body.notes,
        rpe=body.rpe,
        status="in_progress",
    )
    apply_sync_create(session, profile_id=profile.id, record_id=body.id)
    db.add(session)
    db.flush()
    _add_session_exercises(db, session.id, body.exercises)
    mark_sync(db, profile.id, session, "workout_session", "create")
    db.commit()
    db.refresh(session)
    return _workout_response(db, session)


def _add_session_exercises(db: Session, session_id: str, exercises: list) -> None:
    for ex in exercises:
        se = WorkoutSessionExercise(
            id=ex.id or new_uuid(),
            session_id=session_id,
            exercise_id=ex.exercise_id,
            exercise_name=ex.exercise_name,
            order_index=ex.order_index,
            notes=ex.notes,
        )
        db.add(se)
        db.flush()
        for s in ex.sets:
            db.add(
                WorkoutSet(
                    id=s.id or new_uuid(),
                    session_exercise_id=se.id,
                    order_index=s.order_index,
                    reps=s.reps,
                    load_kg=s.load_kg,
                    duration_seconds=s.duration_seconds,
                    distance_m=s.distance_m,
                    rpe=s.rpe,
                    rir=s.rir,
                    rest_seconds=s.rest_seconds,
                    notes=s.notes,
                )
            )


def _workout_response(db: Session, session: WorkoutSession) -> WorkoutSessionResponse:
    session_exercises = db.scalars(
        select(WorkoutSessionExercise)
        .where(WorkoutSessionExercise.session_id == session.id)
        .order_by(WorkoutSessionExercise.order_index)
    ).all()
    exercises_out = []
    for se in session_exercises:
        sets = db.scalars(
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
    return WorkoutSessionResponse(
        id=session.id,
        profile_id=session.profile_id,
        created_at=session.created_at,
        updated_at=session.updated_at,
        revision=session.revision,
        started_at=session.started_at,
        ended_at=session.ended_at,
        log_date=session.log_date,
        timezone=session.timezone,
        title=session.title,
        session_type=session.session_type,
        notes=session.notes,
        rpe=session.rpe,
        status=session.status,
        exercises=exercises_out,
    )


@router.get("/workouts/{session_id}", response_model=WorkoutSessionResponse)
def get_workout(
    session_id: str,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    session = get_or_404(db, WorkoutSession, session_id, profile_id=profile.id)
    return _workout_response(db, session)


@router.get("/workouts", response_model=list[WorkoutSessionResponse])
def list_workouts(
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
    from_date: Optional[date] = Query(None, alias="from"),
    to_date: Optional[date] = Query(None, alias="to"),
):
    stmt = select(WorkoutSession).where(
        WorkoutSession.profile_id == profile.id,
        WorkoutSession.deleted_at.is_(None),
    )
    if from_date:
        stmt = stmt.where(WorkoutSession.log_date >= from_date)
    if to_date:
        stmt = stmt.where(WorkoutSession.log_date <= to_date)
    sessions = db.scalars(stmt.order_by(WorkoutSession.started_at.desc())).all()
    return [_workout_response(db, s) for s in sessions]


@router.post("/workouts/{session_id}/complete", response_model=WorkoutSessionResponse)
def complete_workout(
    session_id: str,
    revision: int = Query(...),
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    session = get_or_404(db, WorkoutSession, session_id, profile_id=profile.id)
    apply_sync_update(
        session,
        expected_revision=revision,
        updates={"status": "completed", "ended_at": utc_now()},
    )
    mark_sync(db, profile.id, session, "workout_session", "update")
    db.commit()
    db.refresh(session)
    return _workout_response(db, session)


@router.post("/workouts/{session_id}/cancel", response_model=WorkoutSessionResponse)
def cancel_workout(
    session_id: str,
    revision: int = Query(...),
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    session = get_or_404(db, WorkoutSession, session_id, profile_id=profile.id)
    apply_sync_update(
        session,
        expected_revision=revision,
        updates={"status": "cancelled", "ended_at": utc_now()},
    )
    mark_sync(db, profile.id, session, "workout_session", "update")
    db.commit()
    db.refresh(session)
    return _workout_response(db, session)


# --- Daily summary ---


@router.get("/daily/{day}", response_model=DailySummaryResponse)
def daily_summary(
    day: date,
    profile: Profile = Depends(get_current_profile),
    db: Session = Depends(get_db),
):
    return build_daily_summary(db, profile, day)
