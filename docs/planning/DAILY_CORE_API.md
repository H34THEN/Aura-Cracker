# Daily Core API (`/api/v1`)

All routes below are **v1-only** (not mounted under legacy `/api`).

Auth: W3 middleware — required in `server` / non-loopback mode; loopback desktop-local unchanged.

Errors: structured JSON `{code, message, details}`; `409` for revision/active-fast conflicts.

## Profile

| Method | Path | Description |
|--------|------|-------------|
| GET | `/profiles/primary` | Current primary profile |

## Habits

| Method | Path | Description |
|--------|------|-------------|
| POST | `/habits` | Create habit |
| GET | `/habits` | List habits |
| GET | `/habits/{id}` | Get habit |
| PATCH | `/habits/{id}` | Update (requires `revision`) |
| POST | `/habits/{id}/archive` | Archive |
| POST | `/habits/{id}/entries` | Log entry |
| GET | `/habits/{id}/entries` | List entries (`from`, `to`) |
| PATCH | `/habits/entries/{id}` | Update entry |
| DELETE | `/habits/entries/{id}` | Soft-delete entry |
| GET | `/habits/daily/{date}` | Due/completion status for date |

## Nutrition

| Method | Path | Description |
|--------|------|-------------|
| POST/GET | `/foods` | CRUD + search `q` |
| GET/PATCH/DELETE | `/foods/{id}` | |
| POST | `/foods/{id}/servings` | Add serving |
| POST/GET | `/food-diary` | Log/list (`day`, `from`, `to`) |
| PATCH/DELETE | `/food-diary/{id}` | |
| POST | `/recipes` | Create with ingredients + totals |
| GET | `/recipes/{id}` | Recipe + calculated totals |
| POST | `/saved-meals` | Create template |
| GET | `/saved-meals/{id}` | Template + totals |
| GET | `/nutrition/daily/{date}` | Daily macro totals |

## Fasting

| Method | Path | Description |
|--------|------|-------------|
| POST | `/fasting/start` | Start fast |
| POST | `/fasting/end` | End active fast |
| GET | `/fasting/current` | Active fast or null |
| GET | `/fasting/history` | History (`from`, `to`) |
| PATCH | `/fasting/{id}` | Correct timestamps |

## Weight

| Method | Path | Description |
|--------|------|-------------|
| POST/GET | `/weight` | Create/list |
| GET | `/weight/latest` | Latest entry |
| GET | `/weight/trend` | 7-day moving average |
| PATCH/DELETE | `/weight/{id}` | |

## Workouts

| Method | Path | Description |
|--------|------|-------------|
| POST/GET | `/exercises` | Exercise library |
| GET/PATCH | `/exercises/{id}` | |
| POST/GET | `/workouts` | Sessions |
| GET | `/workouts/{id}` | Full session + sets |
| POST | `/workouts/{id}/complete` | |
| POST | `/workouts/{id}/cancel` | |

## Daily summary

| Method | Path | Description |
|--------|------|-------------|
| GET | `/daily/{date}` | Deterministic Today aggregate (Oura when present, habits, nutrition, fasting, weight, workouts) |

Legacy Oura/automation routes remain under `/api/v1` via shared legacy router (also at `/api`).
