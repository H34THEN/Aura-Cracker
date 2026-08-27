# ADR-007: Time, date, and unit conventions

## Status
Accepted (W4)

## Context
Daily domains need consistent calendar boundaries and stored units.

## Decision

### Time
- Persist instants as timezone-aware UTC (`DateTime(timezone=True)`).
- Store calendar `log_date` separately for daily views.
- Store IANA timezone name on user-facing records (`timezone` field).
- API accepts ISO-8601 instants; local date derived when omitted.

### Units (canonical storage)
| Quantity | Stored as |
|----------|-----------|
| Weight | kilograms (`weight_kg`) |
| Distance | meters (`distance_m`) |
| Duration | seconds |
| Energy | kcal |
| Macros/minerals | g or mg per field name |

API may accept lb/mi/min; server normalizes on write. Missing nutrient values remain `null`, never coerced to zero.

## Consequences
- Clients must display using user preferences later; server stores canonical values.
- Tests cover lb→kg normalization and local-date derivation.
