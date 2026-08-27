"""Habit schedule due/completion calculations."""

from __future__ import annotations

from datetime import date

from backend.src.daily_core.models import Habit, HabitEntry


def is_habit_due_on(habit: Habit, day: date) -> bool:
    if habit.status != "active":
        return False
    if day < habit.start_date:
        return False
    if habit.end_date and day > habit.end_date:
        return False

    st = habit.schedule_type
    cfg = habit.schedule_config or {}
    if st == "daily":
        return True
    if st == "weekdays":
        weekdays = cfg.get("weekdays") or []
        # ISO weekday: Mon=1 .. Sun=7
        return day.isoweekday() in weekdays
    if st == "times_per_week":
        return True
    return False


def habit_completion_status(
    habit: Habit,
    day: date,
    entries: list[HabitEntry],
) -> dict:
    due = is_habit_due_on(habit, day)
    total_value = sum(e.value or 0 for e in entries)
    mt = habit.measurement_type

    if mt == "boolean":
        completed = any((e.value or 0) >= 1 for e in entries)
        target_met = completed
    elif mt in {"count", "quantity", "duration"}:
        target = habit.target_value or 1.0
        completed = total_value >= target
        target_met = completed
    else:
        completed = len(entries) > 0
        target_met = completed

    weekly_target = None
    weekly_count = None
    if habit.schedule_type == "times_per_week":
        weekly_target = int((habit.schedule_config or {}).get("times_per_week") or 1)
        # Count entries in ISO week containing `day`
        iso = day.isocalendar()
        weekly_count = len(entries)  # caller should pass week-scoped entries
        target_met = weekly_count >= weekly_target

    return {
        "habit_id": habit.id,
        "due": due,
        "completed": target_met if due else False,
        "total_value": total_value,
        "target_value": habit.target_value,
        "measurement_type": habit.measurement_type,
        "entry_count": len(entries),
        "weekly_target": weekly_target,
        "weekly_count": weekly_count,
    }
