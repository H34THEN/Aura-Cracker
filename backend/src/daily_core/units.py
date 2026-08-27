"""Canonical unit normalization for Daily Core quantities."""

from __future__ import annotations

from decimal import Decimal, ROUND_HALF_UP

LB_TO_KG = Decimal("0.45359237")
KM_TO_M = Decimal("1000")
MI_TO_M = Decimal("1609.344")


def _quantize(value: Decimal, places: str = "0.001") -> float:
    return float(value.quantize(Decimal(places), rounding=ROUND_HALF_UP))


def normalize_weight(value: float, unit: str) -> float:
    """Store weight in kilograms."""
    u = unit.strip().lower()
    dec = Decimal(str(value))
    if u in {"kg", "kilogram", "kilograms"}:
        return _quantize(dec)
    if u in {"lb", "lbs", "pound", "pounds"}:
        return _quantize(dec * LB_TO_KG)
    raise ValueError(f"Unsupported weight unit: {unit}")


def normalize_distance(value: float, unit: str) -> float:
    """Store distance in meters."""
    u = unit.strip().lower()
    dec = Decimal(str(value))
    if u in {"m", "meter", "meters"}:
        return _quantize(dec)
    if u in {"km", "kilometer", "kilometers"}:
        return _quantize(dec * KM_TO_M)
    if u in {"mi", "mile", "miles"}:
        return _quantize(dec * MI_TO_M)
    raise ValueError(f"Unsupported distance unit: {unit}")


def normalize_duration_seconds(value: float, unit: str) -> int:
    u = unit.strip().lower()
    if u in {"s", "sec", "second", "seconds"}:
        return int(round(value))
    if u in {"min", "minute", "minutes"}:
        return int(round(value * 60))
    if u in {"h", "hr", "hour", "hours"}:
        return int(round(value * 3600))
    raise ValueError(f"Unsupported duration unit: {unit}")


def nutrient_value_or_none(value: float | None) -> float | None:
    """Distinguish missing from zero — None stays None."""
    if value is None:
        return None
    return float(value)
