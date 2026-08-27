# W6R acceptance record — Physical Android pairing repair

**Date:** 2026-08-27  
**Device:** Nothing A024 (`00021157P002695`, Android 16)  
**Branch:** `fix/android-physical-pairing`

## Root cause

The installed W6 app defaulted to `http://10.0.2.2:8000`, which is the Android **emulator** host alias. On physical hardware that address does not reach the development host, so **Test Connection** and **Save** failed. Because `MainActivity` uses `Setup` as the start destination until `SecureTokenStore.isConfigured()` is true, the user remained on the setup screen with no access to Today/Track/Sync/Settings.

Secondary issues:

- Stale `adb reverse` mappings (`8765`, `8878`) did not match the visible port `8000`.
- Bottom navigation could appear before the first-run setup gate cleared when the nav destination was still resolving.

## Server / ADB (QA session)

| Item | Value |
|------|-------|
| Host server port | **8000** (dedicated W6R QA instance) |
| `adb reverse` | `tcp:8000 tcp:8000` (stale 8765/8878 removed) |
| Android URL default | `http://127.0.0.1:8000` |
| Health via device curl | PASS (`/api/v1/health`) |
| Authenticated bootstrap | PASS (server mode, token configured — token not recorded here) |

## Physical QA matrix (W6R.8)

| Section | Result | Evidence |
|---------|--------|----------|
| **A. Pair/bootstrap** | **PARTIAL** | Repaired APK shows loopback default + ADB hint; device health OK through reverse; full touchscreen pair/bootstrap not completed in this session (token entry requires on-device user action) |
| **B. Desktop ↔ Android habit round-trip** | **NOT RUN** | Requires paired device + desktop against same QA DB |
| **C. Android offline → desktop** | **NOT RUN** | Requires paired device |
| **D. Desktop edit → Android pull** | **NOT RUN** | Requires paired device |
| **E. Intentional conflict (touch UI)** | **NOT RUN** | Requires paired device |
| **F. Restart with pending outbox** | **NOT RUN** | Requires paired device |
| **G. Synthetic Oura parity** | **NOT RUN** | Requires desktop import + paired Android sync |

## Automated regressions

| Suite | Result |
|-------|--------|
| Backend pytest | **54/54 PASS** |
| Android JVM unit tests | **PASS** (includes ConnectionDefaults, ConnectionDiagnostics, StartupNavigation) |
| Android instrumented (A024) | **1/1 PASS** (Room bootstrap) |

## Recommended follow-up before W7

1. On A024: enter QA `AURA_API_TOKEN`, tap **Save & Continue**, confirm Today/Track/Sync/Settings.
2. Complete manual matrix sections B–G against one canonical QA server/data directory shared with desktop.
3. Architect review of this **PARTIAL** W6R report before authorizing W7.
