# Oura Direct — Architecture (W7A)

## Decision summary

**Chosen approach: Option A — Kotlin protocol stack on Android**, with **Python metric
engines on the Aura server** and a **slim offline-capable subset on Android** for
cached daily readouts. **Option B (Rust/JNI from open_oura) is deferred** because
`open_oura` has no declared SPDX license and `mellow` is GPL-3.0. **Option C**
(shared non-Android protocol module) may follow as a extracted Kotlin `ring-protocol`
module if desktop BLE is required later.

Re-evaluate Rust FFI only if:

- open_oura publishes a permissive license, or
- we complete a clean-room Kotlin port and want native acceleration for decode hot paths.

## Layering (Android edge → server canonical)

```text
RingTransport          Android BLE GATT (btleplug concepts → Android BluetoothGatt)
    ↓
RingSession            connect / bond / auth / notifications lifecycle
    ↓
RingProtocol           framing, commands, app-auth (no UI coupling)
    ↓
RingRawEventRepository Room — lossless raw events + cursor
    ↓
RingEventDecoder       tag → normalized observation (versioned)
    ↓
RingObservationRepository
    ↓
MetricEngine (local)   offline Tier-1 summaries only
    ↓
DailyMetricRepository  cached daily documents + provenance
    ↓
SyncOutbox             existing Aura sync → server canonical store
    ↓
UI                     provenance-aware readouts
```

Server-side mirror:

```text
ring ingestion API → canonical observations → analysis/ engines → derived_daily_metrics
                  → baseline_state → daily summary feed → Electron/Android pull
```

## Package layout (proposed)

### Android (`android/app/src/main/java/com/h34then/auracracker/`)

```text
ring/
  transport/     BleRingTransport, connection state machine
  protocol/      packets, auth, history sync commands
  decode/        RingEventDecoder, decoder version constant
  data/          Room entities + DAOs (raw, observations, device, cursor)
  sync/          RingHistorySync orchestrator (transactional cursor advance)
  ui/            Settings → Ring panel + debug section
```

### Backend (`backend/src/`)

```text
ring/              ingestion routes, observation models (new)
analysis/          hrv/, sleep/, readiness/, activity/, baselines/, spo2/, temperature/
```

Follow existing `daily_core/` patterns for migrations and sync entity registration.

## Connection state machine

Explicit states (no UI inference):

`Disconnected → Scanning → Found → Connecting → Bonding → Authenticating → Ready → Syncing → Error`

Persist: last device id (non-secret), last successful sync, history cursor — **not** auth keys in plaintext.

## Security / secret storage

| Secret | Storage |
| --- | --- |
| Aura API token | Existing `SecureTokenStore` (EncryptedSharedPreferences + MasterKey) |
| Ring app-auth key | New `RingCredentialStore` — Android Keystore-backed, same pattern as API token |
| Raw captures (QA) | `research/captures/` gitignored |

Never log auth keys or full raw payloads in production timber/logcat.

## OpenAPI / future cloud adapter

Reserve `OuraCloudAdapter` in canonical ingestion — **not implemented in W7**. Official
OpenAPI spec is reference-only; see `docs/vendor/oura/README.md`.

## Database additions (migrations — names indicative)

| Table | Purpose |
| --- | --- |
| `ring_devices` | paired device metadata, capabilities |
| `ring_raw_events` | lossless payloads, idempotency key |
| `ring_observations` | normalized samples + provenance |
| `ring_sync_cursors` | per-device history cursor |
| `metric_engine_runs` | deterministic run audit |
| `derived_daily_metrics` | engine output documents |
| `baseline_state` | versioned rolling baselines |

Server SQLite mirrors observation + derived layers; raw retention policy TBD.

## W7B implementation slice (next)

1. `ring/transport` — scan + connect + bond only (read-only)
2. `RingCredentialStore` + connection state Flow
3. Settings UI stub: status, battery, last sync (no history yet)
4. Physical acceptance: Matrix A/B from W7 physical matrix (cold connect, battery)

No factory reset, no destructive commands, no history drain until W7D.

## Observability

Structured log tags (debug builds): `RING_SCAN_STARTED`, `RING_CONNECTED`, `RING_AUTH_OK`,
`RING_HISTORY_SYNC_START`, `RING_DECODE_OK`, `RING_DECODE_UNKNOWN`, `METRIC_ENGINE_*`.

## Regression guardrails

W7 work must not break: Daily Core, habits, sync/outbox, Oura ZIP import, secure token
storage, Android navigation, existing desktop server mode.
