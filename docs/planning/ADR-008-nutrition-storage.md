# ADR-008: Extensible nutrition storage

## Status
Accepted (W4)

## Context
Nutrition MVP requires core macros for fast daily totals plus many micronutrients without per-nutrient migrations or a bundled food database.

## Decision
- **Food catalog**: user-created/cached rows only; no bundled provider DB.
- **Core nutrients** on `foods` nullable float columns: energy, protein, carb, fat, fiber, sugar, sodium.
- **Micronutrients** in `extra_nutrients` JSON map: `{code: {amount, unit}}`.
- **Diary entries** copy full `nutrient_snapshot` at log time; edits to `foods` do not alter history.
- **Recipes/saved meals** sum ingredient snapshots deterministically; per-serving derived from yield.

Missing data stays `null`; zero is explicit only when known.

## Consequences
- Daily totals query core columns efficiently; micronutrients available when logged.
- Provider/barcode integration can populate the same shape later without schema churn.
- Typical personal DB remains small (KB–low MB), not GB-scale.
