# ADR-013: Oura daily summary caching on Android

## Status
Accepted (W5)

## Decision
- Do not sync full legacy Oura tables to Room in W5.
- Cache deterministic `GET /api/v1/daily/{date}` JSON for a bounded recent window in `daily_summary_cache`.
- Refresh after successful sync or manual action.

## Consequences
- Today screen shows Oura context offline when cached; no fabrication when absent.
