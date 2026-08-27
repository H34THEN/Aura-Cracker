# Android architecture (W5)

```text
Compose UI (Setup / Today / Sync)
        ↓ ViewModel
   Repository layer
   ├── Room (local source of truth for UI)
   └── Retrofit → /api/v1
        ↓
 SyncCoordinator + OutboxManager
        ↓
 WorkManager (background retry)
```

## Packages

`com.h34then.auracracker`

- `data.local` — Room entities, DAOs, database
- `data.remote` — Retrofit service + DTOs
- `data.sync` — coordinator, outbox, change applier
- `data.security` — encrypted token store
- `ui.*` — Compose screens
- `worker` — periodic sync

UI observes Room `Flow` data; network is never required for reads after bootstrap.

## Health Connect

`health/HealthConnectAdapter.kt` — capability stub only in W5; no ingestion.
