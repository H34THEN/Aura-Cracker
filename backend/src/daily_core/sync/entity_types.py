"""Sync entity type identifiers and aggregate strategy."""

from __future__ import annotations

# Root entities synced independently with full payload in change feed.
INDEPENDENT_ENTITIES = frozenset(
    {
        "habit",
        "habit_entry",
        "food",
        "food_diary_entry",
        "fast_session",
        "weight_entry",
        "body_measurement",
    }
)

# Parent aggregates include child rows in payload (atomic apply on push/pull).
AGGREGATE_ENTITIES = frozenset(
    {
        "recipe",
        "saved_meal",
        "exercise",
        "workout_session",
    }
)

ALL_SYNC_ENTITIES = INDEPENDENT_ENTITIES | AGGREGATE_ENTITIES

MODEL_ENTITY_TYPE = {
    "Habit": "habit",
    "HabitEntry": "habit_entry",
    "Food": "food",
    "FoodDiaryEntry": "food_diary_entry",
    "Recipe": "recipe",
    "SavedMeal": "saved_meal",
    "FastSession": "fast_session",
    "WeightEntry": "weight_entry",
    "BodyMeasurementEntry": "body_measurement",
    "Exercise": "exercise",
    "WorkoutSession": "workout_session",
}
