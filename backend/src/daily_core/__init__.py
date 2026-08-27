"""Daily Core health-platform domains (habits, nutrition, fasting, weight, workouts)."""

from backend.src.daily_core import models  # noqa: F401 — register ORM tables

__all__ = ["models"]
