# Daily Core schema (W4)

Schema version **2** (`v002_daily_core` migration).

## Layout

```
backend/src/daily_core/
  models.py          # ORM tables
  schemas.py         # Pydantic API contracts
  routes.py          # /api/v1 handlers
  summary.py         # deterministic daily aggregation
  profile_service.py # primary profile bootstrap
  base.py            # sync CRUD helpers
  nutrition_utils.py # nutrient snapshots/totals
  habit_utils.py     # schedule/completion logic
  units.py           # canonical unit normalization
  time_utils.py      # UTC + local date helpers
```

## Profile

| Table | Purpose |
|-------|---------|
| `profiles` | Single-user-first ownership; one `is_primary` row seeded at init |

Legacy Oura tables are **not** profile-scoped in W4. They are treated as belonging to the primary profile conceptually until a future migration adds optional linkage.

## Sync-ready root records

User-authored entities use `SyncRecordMixin`:

- `id` UUID (client-supply allowed)
- `profile_id` FK → `profiles`
- `created_at`, `updated_at` UTC
- `deleted_at` soft tombstone
- `revision` monotonic integer (409 on stale update)

Join tables (`food_servings`, `recipe_ingredients`, `workout_sets`, …) use local UUID PKs without revision/tombstone.

## Domains

### Habits
`habits`, `habit_entries`

### Nutrition
`foods`, `food_servings`, `food_diary_entries`, `recipes`, `recipe_ingredients`, `saved_meals`, `saved_meal_items`

Core nutrients on `foods` columns; `extra_nutrients` JSON for micronutrients. Diary entries store immutable `nutrient_snapshot`.

### Fasting
`fast_sessions` — at most one active (`ended_at IS NULL`) per profile

### Weight / body
`weight_entries` (canonical `weight_kg`), `body_measurement_entries` (extensible type/value/unit)

### Workouts
`exercises`, `exercise_videos`, `workout_sessions`, `workout_session_exercises`, `workout_sets`

## Indexes

Composite indexes on `(profile_id, log_date)` / `(profile_id, timestamp)` patterns for diary, habits, weight, workouts; food name/barcode/provider lookups.

## Storage estimate

Personal DB stores only user-created/cached foods (typically tens–hundreds of rows), not a bundled catalog. Core macros as columns keep daily totals fast; JSON micronutrients add ~200–500 bytes per food when populated.
