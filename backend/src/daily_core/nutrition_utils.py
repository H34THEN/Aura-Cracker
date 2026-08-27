"""Nutrient snapshot helpers — core columns + extensible micronutrients."""

from __future__ import annotations

from copy import deepcopy
from typing import Any

CORE_KEYS = (
    "energy_kcal",
    "protein_g",
    "carbohydrate_g",
    "fat_g",
    "fiber_g",
    "sugar_g",
    "sodium_mg",
)


def nutrients_from_food(food: Any, *, serving_multiplier: float = 1.0) -> dict:
    """Build a nutrient map from a Food ORM row."""
    snap: dict[str, Any] = {}
    for key in CORE_KEYS:
        val = getattr(food, key, None)
        if val is not None:
            snap[key] = float(val) * serving_multiplier
    extra = getattr(food, "extra_nutrients", None) or {}
    if extra:
        scaled_extra = {}
        for code, payload in extra.items():
            if isinstance(payload, dict) and payload.get("amount") is not None:
                scaled_extra[code] = {
                    "amount": float(payload["amount"]) * serving_multiplier,
                    "unit": payload.get("unit"),
                }
            else:
                scaled_extra[code] = payload
        snap["extra"] = scaled_extra
    return snap


def scale_snapshot(snapshot: dict, multiplier: float) -> dict:
    out = deepcopy(snapshot)
    for key in CORE_KEYS:
        if key in out and out[key] is not None:
            out[key] = float(out[key]) * multiplier
    extra = out.get("extra") or {}
    for code, payload in extra.items():
        if isinstance(payload, dict) and payload.get("amount") is not None:
            payload["amount"] = float(payload["amount"]) * multiplier
    return out


def sum_snapshots(snapshots: list[dict]) -> dict:
    total: dict[str, Any] = {}
    extra_totals: dict[str, dict] = {}
    for snap in snapshots:
        for key in CORE_KEYS:
            val = snap.get(key)
            if val is None:
                continue
            total[key] = total.get(key, 0.0) + float(val)
        for code, payload in (snap.get("extra") or {}).items():
            if not isinstance(payload, dict) or payload.get("amount") is None:
                continue
            bucket = extra_totals.setdefault(code, {"amount": 0.0, "unit": payload.get("unit")})
            bucket["amount"] += float(payload["amount"])
    if extra_totals:
        total["extra"] = extra_totals
    return total


def food_payload_from_input(data: dict) -> dict:
    """Normalize create/update payload for Food."""
    payload = dict(data)
    extra = payload.pop("extra_nutrients", None)
    if extra is not None:
        payload["extra_nutrients"] = extra
    for key in CORE_KEYS:
        if key in payload:
            payload[key] = data[key] if data[key] is not None else None
    return payload
