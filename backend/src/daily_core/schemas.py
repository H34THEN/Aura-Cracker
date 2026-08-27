"""Pydantic schemas for Daily Core `/api/v1` routes."""

from __future__ import annotations

from datetime import date, datetime
from typing import Any, Optional

from pydantic import BaseModel, ConfigDict, Field


class ErrorResponse(BaseModel):
    code: str
    message: str
    details: dict = Field(default_factory=dict)


class SyncMetaResponse(BaseModel):
    id: str
    profile_id: str
    created_at: datetime
    updated_at: datetime
    revision: int


class ProfileResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: str
    display_name: str
    is_primary: bool
    created_at: datetime
    updated_at: datetime


# --- Habits ---


class HabitCreate(BaseModel):
    id: Optional[str] = None
    name: str
    description: Optional[str] = None
    measurement_type: str
    target_value: Optional[float] = None
    unit: Optional[str] = None
    status: str = "active"
    start_date: date
    end_date: Optional[date] = None
    schedule_type: str
    schedule_config: dict = Field(default_factory=dict)
    timezone: str = "UTC"


class HabitUpdate(BaseModel):
    revision: int
    name: Optional[str] = None
    description: Optional[str] = None
    target_value: Optional[float] = None
    unit: Optional[str] = None
    status: Optional[str] = None
    end_date: Optional[date] = None
    schedule_type: Optional[str] = None
    schedule_config: Optional[dict] = None
    timezone: Optional[str] = None


class HabitResponse(SyncMetaResponse):
    model_config = ConfigDict(from_attributes=True)

    name: str
    description: Optional[str] = None
    measurement_type: str
    target_value: Optional[float] = None
    unit: Optional[str] = None
    status: str
    start_date: date
    end_date: Optional[date] = None
    schedule_type: str
    schedule_config: dict
    timezone: str


class HabitEntryCreate(BaseModel):
    id: Optional[str] = None
    log_date: date
    event_at: Optional[datetime] = None
    value: Optional[float] = None
    notes: Optional[str] = None
    timezone: str = "UTC"


class HabitEntryUpdate(BaseModel):
    revision: int
    value: Optional[float] = None
    notes: Optional[str] = None
    event_at: Optional[datetime] = None


class HabitEntryResponse(SyncMetaResponse):
    model_config = ConfigDict(from_attributes=True)

    habit_id: str
    log_date: date
    event_at: Optional[datetime] = None
    value: Optional[float] = None
    notes: Optional[str] = None
    timezone: str


class HabitDailyStatus(BaseModel):
    habit_id: str
    due: bool
    completed: bool
    total_value: float
    target_value: Optional[float] = None
    measurement_type: str
    entry_count: int
    weekly_target: Optional[int] = None
    weekly_count: Optional[int] = None


# --- Nutrition ---


class NutrientExtra(BaseModel):
    amount: Optional[float] = None
    unit: Optional[str] = None


class FoodCreate(BaseModel):
    id: Optional[str] = None
    name: str
    brand: Optional[str] = None
    barcode: Optional[str] = None
    provider_name: Optional[str] = None
    provider_record_id: Optional[str] = None
    source: str = "manual"
    energy_kcal: Optional[float] = None
    protein_g: Optional[float] = None
    carbohydrate_g: Optional[float] = None
    fat_g: Optional[float] = None
    fiber_g: Optional[float] = None
    sugar_g: Optional[float] = None
    sodium_mg: Optional[float] = None
    extra_nutrients: Optional[dict[str, NutrientExtra | dict]] = None


class FoodUpdate(BaseModel):
    revision: int
    name: Optional[str] = None
    brand: Optional[str] = None
    energy_kcal: Optional[float] = None
    protein_g: Optional[float] = None
    carbohydrate_g: Optional[float] = None
    fat_g: Optional[float] = None
    fiber_g: Optional[float] = None
    sugar_g: Optional[float] = None
    sodium_mg: Optional[float] = None
    extra_nutrients: Optional[dict] = None


class FoodServingCreate(BaseModel):
    id: Optional[str] = None
    label: str
    amount: float
    unit: str
    grams_equivalent: Optional[float] = None


class FoodServingResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: str
    food_id: str
    label: str
    amount: float
    unit: str
    grams_equivalent: Optional[float] = None


class FoodResponse(SyncMetaResponse):
    model_config = ConfigDict(from_attributes=True)

    name: str
    brand: Optional[str] = None
    barcode: Optional[str] = None
    provider_name: Optional[str] = None
    provider_record_id: Optional[str] = None
    source: str
    energy_kcal: Optional[float] = None
    protein_g: Optional[float] = None
    carbohydrate_g: Optional[float] = None
    fat_g: Optional[float] = None
    fiber_g: Optional[float] = None
    sugar_g: Optional[float] = None
    sodium_mg: Optional[float] = None
    extra_nutrients: Optional[dict] = None
    servings: list[FoodServingResponse] = Field(default_factory=list)


class FoodDiaryEntryCreate(BaseModel):
    id: Optional[str] = None
    logged_at: datetime
    log_date: date
    timezone: str
    meal_category: Optional[str] = None
    serving_amount: float = 1.0
    serving_unit: str = "serving"
    food_id: Optional[str] = None
    food_name_snapshot: Optional[str] = None
    nutrient_snapshot: Optional[dict] = None
    notes: Optional[str] = None


class FoodDiaryEntryUpdate(BaseModel):
    revision: int
    serving_amount: Optional[float] = None
    meal_category: Optional[str] = None
    notes: Optional[str] = None


class FoodDiaryEntryResponse(SyncMetaResponse):
    model_config = ConfigDict(from_attributes=True)

    logged_at: datetime
    log_date: date
    timezone: str
    meal_category: Optional[str] = None
    serving_amount: float
    serving_unit: str
    food_id: Optional[str] = None
    food_name_snapshot: str
    nutrient_snapshot: dict
    notes: Optional[str] = None


class RecipeIngredientCreate(BaseModel):
    id: Optional[str] = None
    food_id: Optional[str] = None
    food_name: str
    serving_amount: float
    serving_unit: str
    nutrient_snapshot: Optional[dict] = None
    order_index: int = 0


class RecipeCreate(BaseModel):
    id: Optional[str] = None
    name: str
    servings_yield: float = 1.0
    notes: Optional[str] = None
    ingredients: list[RecipeIngredientCreate] = Field(default_factory=list)


class RecipeResponse(SyncMetaResponse):
    model_config = ConfigDict(from_attributes=True)

    name: str
    servings_yield: float
    notes: Optional[str] = None
    ingredients: list[dict] = Field(default_factory=list)
    nutrient_totals: dict = Field(default_factory=dict)
    per_serving: dict = Field(default_factory=dict)


class SavedMealItemCreate(BaseModel):
    id: Optional[str] = None
    food_id: Optional[str] = None
    food_name: str
    serving_amount: float
    serving_unit: str
    nutrient_snapshot: Optional[dict] = None
    order_index: int = 0


class SavedMealCreate(BaseModel):
    id: Optional[str] = None
    name: str
    notes: Optional[str] = None
    items: list[SavedMealItemCreate] = Field(default_factory=list)


class SavedMealResponse(SyncMetaResponse):
    model_config = ConfigDict(from_attributes=True)

    name: str
    notes: Optional[str] = None
    items: list[dict] = Field(default_factory=list)
    nutrient_totals: dict = Field(default_factory=dict)


class NutritionDailyTotals(BaseModel):
    log_date: date
    totals: dict = Field(default_factory=dict)
    entry_count: int = 0


# --- Fasting ---


class FastStart(BaseModel):
    id: Optional[str] = None
    started_at: Optional[datetime] = None
    target_duration_seconds: Optional[int] = None
    preset_label: Optional[str] = None
    timezone: str = "UTC"
    notes: Optional[str] = None


class FastEnd(BaseModel):
    revision: int
    ended_at: Optional[datetime] = None
    notes: Optional[str] = None


class FastUpdate(BaseModel):
    revision: int
    started_at: Optional[datetime] = None
    ended_at: Optional[datetime] = None
    notes: Optional[str] = None


class FastSessionResponse(SyncMetaResponse):
    model_config = ConfigDict(from_attributes=True)

    started_at: datetime
    ended_at: Optional[datetime] = None
    target_duration_seconds: Optional[int] = None
    preset_label: Optional[str] = None
    log_date: date
    timezone: str
    notes: Optional[str] = None
    duration_seconds: Optional[int] = None
    is_active: bool


# --- Weight ---


class WeightEntryCreate(BaseModel):
    id: Optional[str] = None
    measured_at: datetime
    log_date: Optional[date] = None
    timezone: str = "UTC"
    weight: float
    unit: str = "kg"
    source: str = "manual"
    notes: Optional[str] = None


class WeightEntryUpdate(BaseModel):
    revision: int
    weight: Optional[float] = None
    unit: Optional[str] = None
    measured_at: Optional[datetime] = None
    notes: Optional[str] = None


class WeightEntryResponse(SyncMetaResponse):
    model_config = ConfigDict(from_attributes=True)

    measured_at: datetime
    log_date: date
    timezone: str
    weight_kg: float
    input_unit: Optional[str] = None
    source: str
    notes: Optional[str] = None


class WeightTrendResponse(BaseModel):
    latest_kg: Optional[float] = None
    moving_average_7d_kg: Optional[float] = None
    sample_count: int = 0


# --- Workouts ---


class ExerciseVideoCreate(BaseModel):
    id: Optional[str] = None
    url: str
    provider_type: str = "url"
    title: Optional[str] = None
    creator: Optional[str] = None
    start_offset_seconds: Optional[int] = None
    notes: Optional[str] = None


class ExerciseCreate(BaseModel):
    id: Optional[str] = None
    name: str
    exercise_type: str
    movement_pattern: Optional[str] = None
    equipment: Optional[str] = None
    muscle_groups: Optional[list[str]] = None
    instructions: Optional[str] = None
    is_bodyweight: bool = False
    status: str = "active"
    videos: list[ExerciseVideoCreate] = Field(default_factory=list)


class ExerciseUpdate(BaseModel):
    revision: int
    name: Optional[str] = None
    exercise_type: Optional[str] = None
    movement_pattern: Optional[str] = None
    equipment: Optional[str] = None
    muscle_groups: Optional[list[str]] = None
    instructions: Optional[str] = None
    is_bodyweight: Optional[bool] = None
    status: Optional[str] = None


class ExerciseResponse(SyncMetaResponse):
    model_config = ConfigDict(from_attributes=True)

    name: str
    exercise_type: str
    movement_pattern: Optional[str] = None
    equipment: Optional[str] = None
    muscle_groups: Optional[list] = None
    instructions: Optional[str] = None
    is_bodyweight: bool
    status: str
    videos: list[dict] = Field(default_factory=list)


class WorkoutSetCreate(BaseModel):
    id: Optional[str] = None
    order_index: int = 0
    reps: Optional[int] = None
    load_kg: Optional[float] = None
    duration_seconds: Optional[int] = None
    distance_m: Optional[float] = None
    rpe: Optional[float] = None
    rir: Optional[int] = None
    rest_seconds: Optional[int] = None
    notes: Optional[str] = None


class WorkoutSessionExerciseCreate(BaseModel):
    id: Optional[str] = None
    exercise_id: Optional[str] = None
    exercise_name: str
    order_index: int = 0
    notes: Optional[str] = None
    sets: list[WorkoutSetCreate] = Field(default_factory=list)


class WorkoutSessionCreate(BaseModel):
    id: Optional[str] = None
    started_at: Optional[datetime] = None
    log_date: Optional[date] = None
    timezone: str = "UTC"
    title: Optional[str] = None
    session_type: str = "other"
    notes: Optional[str] = None
    rpe: Optional[float] = None
    exercises: list[WorkoutSessionExerciseCreate] = Field(default_factory=list)


class WorkoutSessionResponse(SyncMetaResponse):
    model_config = ConfigDict(from_attributes=True)

    started_at: datetime
    ended_at: Optional[datetime] = None
    log_date: date
    timezone: str
    title: Optional[str] = None
    session_type: str
    notes: Optional[str] = None
    rpe: Optional[float] = None
    status: str
    exercises: list[dict] = Field(default_factory=list)


# --- Daily summary ---


class DailySummaryResponse(BaseModel):
    date: date
    profile_id: str
    oura: Optional[dict] = None
    habits: list[HabitDailyStatus] = Field(default_factory=list)
    nutrition: NutritionDailyTotals
    fasting: Optional[FastSessionResponse] = None
    weight: Optional[WeightEntryResponse] = None
    workouts: list[dict] = Field(default_factory=list)
