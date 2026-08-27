# Android local Room schema (W5)

Version 1 (migration framework configured via Room `@Database(version = 1)`).

## Cached entities

| Table | Purpose |
|-------|---------|
| `profile` | Primary profile from bootstrap |
| `habits`, `habit_entries` | Habit tracking |
| `foods`, `food_diary_entries` | Nutrition |
| `fast_sessions` | Fasting |
| `weight_entries` | Weight |
| `exercises`, `workout_sessions` | Workouts (sets embedded JSON) |
| `daily_summary_cache` | `/api/v1/daily/{date}` JSON snapshots |

## Sync metadata

| Table | Purpose |
|-------|---------|
| `sync_cursor` | Last applied server sequence |
| `outbox_mutations` | Pending push queue |
| `sync_conflicts` | Unresolved revision conflicts |

UUID + revision columns mirror server contract.
