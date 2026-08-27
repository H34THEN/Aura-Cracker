"""Migration v2 — Daily Core tables (profile, habits, nutrition, fasting, weight, workouts)."""

from __future__ import annotations

from sqlalchemy import text
from sqlalchemy.engine import Connection

from backend.src.migrations.base import Migration

_DAILY_CORE_DDL = """
CREATE TABLE IF NOT EXISTS profiles (
    id TEXT PRIMARY KEY,
    display_name TEXT NOT NULL,
    is_primary INTEGER NOT NULL DEFAULT 0,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_profiles_is_primary ON profiles (is_primary);

CREATE TABLE IF NOT EXISTS habits (
    id TEXT PRIMARY KEY,
    profile_id TEXT NOT NULL REFERENCES profiles(id),
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    deleted_at TEXT,
    revision INTEGER NOT NULL DEFAULT 1,
    name TEXT NOT NULL,
    description TEXT,
    measurement_type TEXT NOT NULL,
    target_value REAL,
    unit TEXT,
    status TEXT NOT NULL DEFAULT 'active',
    start_date TEXT NOT NULL,
    end_date TEXT,
    schedule_type TEXT NOT NULL,
    schedule_config TEXT NOT NULL DEFAULT '{}',
    timezone TEXT NOT NULL DEFAULT 'UTC'
);
CREATE INDEX IF NOT EXISTS ix_habits_profile_id ON habits (profile_id);
CREATE INDEX IF NOT EXISTS ix_habits_profile_status ON habits (profile_id, status);

CREATE TABLE IF NOT EXISTS habit_entries (
    id TEXT PRIMARY KEY,
    profile_id TEXT NOT NULL REFERENCES profiles(id),
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    deleted_at TEXT,
    revision INTEGER NOT NULL DEFAULT 1,
    habit_id TEXT NOT NULL REFERENCES habits(id),
    log_date TEXT NOT NULL,
    event_at TEXT,
    value REAL,
    notes TEXT,
    timezone TEXT NOT NULL DEFAULT 'UTC'
);
CREATE INDEX IF NOT EXISTS ix_habit_entries_habit_date ON habit_entries (habit_id, log_date);
CREATE INDEX IF NOT EXISTS ix_habit_entries_profile_date ON habit_entries (profile_id, log_date);

CREATE TABLE IF NOT EXISTS foods (
    id TEXT PRIMARY KEY,
    profile_id TEXT NOT NULL REFERENCES profiles(id),
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    deleted_at TEXT,
    revision INTEGER NOT NULL DEFAULT 1,
    name TEXT NOT NULL,
    brand TEXT,
    barcode TEXT,
    provider_name TEXT,
    provider_record_id TEXT,
    source TEXT NOT NULL DEFAULT 'manual',
    energy_kcal REAL,
    protein_g REAL,
    carbohydrate_g REAL,
    fat_g REAL,
    fiber_g REAL,
    sugar_g REAL,
    sodium_mg REAL,
    extra_nutrients TEXT
);
CREATE INDEX IF NOT EXISTS ix_foods_profile_name ON foods (profile_id, name);
CREATE INDEX IF NOT EXISTS ix_foods_barcode ON foods (barcode);
CREATE INDEX IF NOT EXISTS ix_foods_provider ON foods (provider_name, provider_record_id);

CREATE TABLE IF NOT EXISTS food_servings (
    id TEXT PRIMARY KEY,
    food_id TEXT NOT NULL REFERENCES foods(id),
    label TEXT NOT NULL,
    amount REAL NOT NULL,
    unit TEXT NOT NULL,
    grams_equivalent REAL
);
CREATE INDEX IF NOT EXISTS ix_food_servings_food_id ON food_servings (food_id);

CREATE TABLE IF NOT EXISTS food_diary_entries (
    id TEXT PRIMARY KEY,
    profile_id TEXT NOT NULL REFERENCES profiles(id),
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    deleted_at TEXT,
    revision INTEGER NOT NULL DEFAULT 1,
    logged_at TEXT NOT NULL,
    log_date TEXT NOT NULL,
    timezone TEXT NOT NULL,
    meal_category TEXT,
    serving_amount REAL NOT NULL,
    serving_unit TEXT NOT NULL,
    food_id TEXT REFERENCES foods(id),
    food_name_snapshot TEXT NOT NULL,
    nutrient_snapshot TEXT NOT NULL DEFAULT '{}',
    notes TEXT
);
CREATE INDEX IF NOT EXISTS ix_food_diary_profile_date ON food_diary_entries (profile_id, log_date);

CREATE TABLE IF NOT EXISTS recipes (
    id TEXT PRIMARY KEY,
    profile_id TEXT NOT NULL REFERENCES profiles(id),
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    deleted_at TEXT,
    revision INTEGER NOT NULL DEFAULT 1,
    name TEXT NOT NULL,
    servings_yield REAL NOT NULL DEFAULT 1,
    notes TEXT
);

CREATE TABLE IF NOT EXISTS recipe_ingredients (
    id TEXT PRIMARY KEY,
    recipe_id TEXT NOT NULL REFERENCES recipes(id),
    food_id TEXT REFERENCES foods(id),
    food_name TEXT NOT NULL,
    serving_amount REAL NOT NULL,
    serving_unit TEXT NOT NULL,
    nutrient_snapshot TEXT NOT NULL DEFAULT '{}',
    order_index INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS ix_recipe_ingredients_recipe_id ON recipe_ingredients (recipe_id);

CREATE TABLE IF NOT EXISTS saved_meals (
    id TEXT PRIMARY KEY,
    profile_id TEXT NOT NULL REFERENCES profiles(id),
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    deleted_at TEXT,
    revision INTEGER NOT NULL DEFAULT 1,
    name TEXT NOT NULL,
    notes TEXT
);

CREATE TABLE IF NOT EXISTS saved_meal_items (
    id TEXT PRIMARY KEY,
    saved_meal_id TEXT NOT NULL REFERENCES saved_meals(id),
    food_id TEXT REFERENCES foods(id),
    food_name TEXT NOT NULL,
    serving_amount REAL NOT NULL,
    serving_unit TEXT NOT NULL,
    nutrient_snapshot TEXT NOT NULL DEFAULT '{}',
    order_index INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS ix_saved_meal_items_meal_id ON saved_meal_items (saved_meal_id);

CREATE TABLE IF NOT EXISTS fast_sessions (
    id TEXT PRIMARY KEY,
    profile_id TEXT NOT NULL REFERENCES profiles(id),
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    deleted_at TEXT,
    revision INTEGER NOT NULL DEFAULT 1,
    started_at TEXT NOT NULL,
    ended_at TEXT,
    target_duration_seconds INTEGER,
    preset_label TEXT,
    log_date TEXT NOT NULL,
    timezone TEXT NOT NULL,
    notes TEXT
);
CREATE INDEX IF NOT EXISTS ix_fast_sessions_profile_active ON fast_sessions (profile_id, ended_at);
CREATE INDEX IF NOT EXISTS ix_fast_sessions_profile_started ON fast_sessions (profile_id, started_at);

CREATE TABLE IF NOT EXISTS weight_entries (
    id TEXT PRIMARY KEY,
    profile_id TEXT NOT NULL REFERENCES profiles(id),
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    deleted_at TEXT,
    revision INTEGER NOT NULL DEFAULT 1,
    measured_at TEXT NOT NULL,
    log_date TEXT NOT NULL,
    timezone TEXT NOT NULL,
    weight_kg REAL NOT NULL,
    input_unit TEXT,
    source TEXT NOT NULL DEFAULT 'manual',
    notes TEXT
);
CREATE INDEX IF NOT EXISTS ix_weight_entries_profile_date ON weight_entries (profile_id, log_date);

CREATE TABLE IF NOT EXISTS body_measurement_entries (
    id TEXT PRIMARY KEY,
    profile_id TEXT NOT NULL REFERENCES profiles(id),
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    deleted_at TEXT,
    revision INTEGER NOT NULL DEFAULT 1,
    measured_at TEXT NOT NULL,
    log_date TEXT NOT NULL,
    timezone TEXT NOT NULL,
    measurement_type TEXT NOT NULL,
    value REAL NOT NULL,
    unit TEXT NOT NULL,
    source TEXT NOT NULL DEFAULT 'manual',
    notes TEXT
);
CREATE INDEX IF NOT EXISTS ix_body_measurements_profile_date ON body_measurement_entries (profile_id, log_date);

CREATE TABLE IF NOT EXISTS exercises (
    id TEXT PRIMARY KEY,
    profile_id TEXT NOT NULL REFERENCES profiles(id),
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    deleted_at TEXT,
    revision INTEGER NOT NULL DEFAULT 1,
    name TEXT NOT NULL,
    exercise_type TEXT NOT NULL,
    movement_pattern TEXT,
    equipment TEXT,
    muscle_groups TEXT,
    instructions TEXT,
    is_bodyweight INTEGER NOT NULL DEFAULT 0,
    status TEXT NOT NULL DEFAULT 'active'
);
CREATE INDEX IF NOT EXISTS ix_exercises_profile_type ON exercises (profile_id, exercise_type);
CREATE INDEX IF NOT EXISTS ix_exercises_profile_name ON exercises (profile_id, name);

CREATE TABLE IF NOT EXISTS exercise_videos (
    id TEXT PRIMARY KEY,
    exercise_id TEXT NOT NULL REFERENCES exercises(id),
    url TEXT NOT NULL,
    provider_type TEXT NOT NULL,
    title TEXT,
    creator TEXT,
    start_offset_seconds INTEGER,
    notes TEXT
);
CREATE INDEX IF NOT EXISTS ix_exercise_videos_exercise_id ON exercise_videos (exercise_id);

CREATE TABLE IF NOT EXISTS workout_sessions (
    id TEXT PRIMARY KEY,
    profile_id TEXT NOT NULL REFERENCES profiles(id),
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    deleted_at TEXT,
    revision INTEGER NOT NULL DEFAULT 1,
    started_at TEXT NOT NULL,
    ended_at TEXT,
    log_date TEXT NOT NULL,
    timezone TEXT NOT NULL,
    title TEXT,
    session_type TEXT NOT NULL DEFAULT 'other',
    notes TEXT,
    rpe REAL,
    status TEXT NOT NULL DEFAULT 'in_progress'
);
CREATE INDEX IF NOT EXISTS ix_workout_sessions_profile_date ON workout_sessions (profile_id, log_date);

CREATE TABLE IF NOT EXISTS workout_session_exercises (
    id TEXT PRIMARY KEY,
    session_id TEXT NOT NULL REFERENCES workout_sessions(id),
    exercise_id TEXT REFERENCES exercises(id),
    exercise_name TEXT NOT NULL,
    order_index INTEGER NOT NULL DEFAULT 0,
    notes TEXT
);
CREATE INDEX IF NOT EXISTS ix_workout_session_exercises_session_id ON workout_session_exercises (session_id);

CREATE TABLE IF NOT EXISTS workout_sets (
    id TEXT PRIMARY KEY,
    session_exercise_id TEXT NOT NULL REFERENCES workout_session_exercises(id),
    order_index INTEGER NOT NULL DEFAULT 0,
    reps INTEGER,
    load_kg REAL,
    duration_seconds INTEGER,
    distance_m REAL,
    rpe REAL,
    rir INTEGER,
    rest_seconds INTEGER,
    notes TEXT
);
CREATE INDEX IF NOT EXISTS ix_workout_sets_session_exercise_id ON workout_sets (session_exercise_id);
"""


def upgrade(conn: Connection) -> None:
    for statement in _DAILY_CORE_DDL.split(";"):
        sql = statement.strip()
        if sql:
            conn.execute(text(sql))


migration = Migration(
    version=2,
    description="Daily Core: profile, habits, nutrition, fasting, weight, workouts",
    upgrade=upgrade,
)
