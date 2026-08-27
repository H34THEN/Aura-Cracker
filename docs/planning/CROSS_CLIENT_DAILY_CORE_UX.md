# Cross-client Daily Core UX (W6)

## Shared concepts

Both Android (Compose/Room, offline-first) and React/Electron (HTTP API) expose the same Daily Core domains:

| Domain | Android | Desktop |
|--------|---------|---------|
| Today | Room + cached `/api/v1/daily/{date}` | `DailyTodayPage` |
| Habits | `HabitsScreen` | `HabitsPage` |
| Nutrition | `NutritionScreen` | `NutritionPage` |
| Fasting | `FastingScreen` | `FastingPage` |
| Weight | `WeightScreen` | `WeightPage` |
| Workouts | `WorkoutsScreen` | `WorkoutsPage` |
| Oura context | `OuraScreen` + Today cache | Today + Oura widgets |
| Sync | `SyncScreen` + conflict detail | Server canonical |
| Appearance | `SettingsScreen` colorways | `AppearancePage` |

## Data flow

```text
Desktop write → FastAPI /api/v1 → SQLite
Android offline write → Room + outbox → push → server
Android online → pull → Room
```

## Terminology

- **Due / Complete** — habit daily status from server rules
- **Pending sync** — outbox mutations not yet applied server-side
- **Conflict** — revision mismatch; never silently discarded on Android
