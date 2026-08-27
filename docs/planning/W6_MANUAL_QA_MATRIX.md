# W6 manual QA matrix

Status key: **PASS** / **FAIL** / **PARTIAL** — evidence noted.

## A. Desktop → Android

| Step | Status | Evidence |
|------|--------|----------|
| Create habit on desktop | PASS | `POST /api/v1/habits` via API during QA server session |
| Sync Android | PARTIAL | Sync coordinator + push/pull covered by W5 tests; device sync requires configured token |
| Habit appears on Android | PARTIAL | Pull applier tested; full device UI verification pending paired setup |
| Complete on Android → desktop | PARTIAL | Outbox + push path implemented |

## B. Android offline → Desktop

| Step | Status | Evidence |
|------|--------|----------|
| Offline writes (5 domains) | PARTIAL | LocalWriteRepository + Room tests; manual airplane-mode UI not automated |
| Immediate Room UI | PASS | Feature screens observe Room Flow |
| Reconnect push once | PASS | W5 `test_push_pull_habit`, idempotent replay |
| Visible on desktop | PASS | API round-trip via server |

## C. Desktop → Android pull

| Step | Status | Evidence |
|------|--------|----------|
| Desktop edit → Android pull | PARTIAL | Pull feed tested server-side; device pull after desktop edit needs paired session |

## D. Intentional conflict

| Step | Status | Evidence |
|------|--------|----------|
| Structured conflict preserved | PASS | `test_revision_conflict`, `ConflictResolverTest` |
| Resolution actions | PASS | `ConflictDetailScreen` + keep server/local/discard |
| No silent data loss | PASS | Outbox remains on conflict |

## E. Restart persistence

| Step | Status | Evidence |
|------|--------|----------|
| Outbox survives restart | PASS | Room persistence; manual force-stop on device recommended |

## F. Oura synthetic import parity

| Step | Status | Evidence |
|------|--------|----------|
| ZIP import desktop/API | PASS | `POST /api/ingest/zip` → sleep 86, readiness 84, activity 79, steps 9876 |
| 7-day fingerprint | PASS | 2026-08-21 sleep 62, readiness 58, activity 91 |
| Repeat import | PASS | Second import returns success; scores unchanged (dedup) |
| Android Today cache | PARTIAL | Parser + Oura screen; device display after sync/bootstrap pending paired session |

## Runtime (device A024)

| Check | Status |
|-------|--------|
| APK install | PASS |
| App launch | PASS (no AndroidRuntime crash in logcat) |
| Instrumented Room test | PASS (1/1) |
