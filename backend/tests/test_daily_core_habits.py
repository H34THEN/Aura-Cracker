"""Habit domain API tests."""

from __future__ import annotations

from datetime import date


def _create_habit(client, **overrides):
    payload = {
        "name": "Test habit",
        "measurement_type": "boolean",
        "start_date": "2024-06-01",
        "schedule_type": "daily",
    }
    payload.update(overrides)
    return client.post("/api/v1/habits", json=payload)


def test_boolean_daily_habit(app_client):
    habit = _create_habit(
        app_client, name="Brush teeth", measurement_type="boolean"
    ).json()
    entry = app_client.post(
        f"/api/v1/habits/{habit['id']}/entries",
        json={"log_date": "2024-06-01", "value": 1},
    )
    assert entry.status_code == 201
    daily = app_client.get("/api/v1/habits/daily/2024-06-01").json()
    row = next(r for r in daily if r["habit_id"] == habit["id"])
    assert row["completed"] is True


def test_count_habit(app_client):
    habit = _create_habit(
        app_client,
        name="Glasses of water",
        measurement_type="count",
        target_value=8,
    ).json()
    app_client.post(
        f"/api/v1/habits/{habit['id']}/entries",
        json={"log_date": "2024-06-02", "value": 4},
    )
    daily = app_client.get("/api/v1/habits/daily/2024-06-02").json()
    row = next(r for r in daily if r["habit_id"] == habit["id"])
    assert row["total_value"] == 4
    assert row["completed"] is False


def test_duration_habit(app_client):
    habit = _create_habit(
        app_client,
        name="Reading",
        measurement_type="duration",
        target_value=1800,
        unit="seconds",
    ).json()
    app_client.post(
        f"/api/v1/habits/{habit['id']}/entries",
        json={"log_date": "2024-06-03", "value": 2000},
    )
    daily = app_client.get("/api/v1/habits/daily/2024-06-03").json()
    row = next(r for r in daily if r["habit_id"] == habit["id"])
    assert row["completed"] is True


def test_quantity_habit(app_client):
    habit = _create_habit(
        app_client,
        name="Protein",
        measurement_type="quantity",
        target_value=120,
        unit="g",
    ).json()
    app_client.post(
        f"/api/v1/habits/{habit['id']}/entries",
        json={"log_date": "2024-06-04", "value": 130},
    )
    daily = app_client.get("/api/v1/habits/daily/2024-06-04").json()
    row = next(r for r in daily if r["habit_id"] == habit["id"])
    assert row["completed"] is True


def test_weekday_schedule(app_client):
    habit = _create_habit(
        app_client,
        name="Gym",
        measurement_type="boolean",
        schedule_type="weekdays",
        schedule_config={"weekdays": [1, 3, 5]},
    ).json()
    monday = app_client.get("/api/v1/habits/daily/2024-06-03").json()  # Monday
    tuesday = app_client.get("/api/v1/habits/daily/2024-06-04").json()
    mon = next(r for r in monday if r["habit_id"] == habit["id"])
    tue = next(r for r in tuesday if r["habit_id"] == habit["id"])
    assert mon["due"] is True
    assert tue["due"] is False


def test_times_per_week_schedule(app_client):
    habit = _create_habit(
        app_client,
        name="Run",
        measurement_type="boolean",
        schedule_type="times_per_week",
        schedule_config={"times_per_week": 2},
    ).json()
    app_client.post(
        f"/api/v1/habits/{habit['id']}/entries",
        json={"log_date": "2024-06-03", "value": 1},
    )
    app_client.post(
        f"/api/v1/habits/{habit['id']}/entries",
        json={"log_date": "2024-06-05", "value": 1},
    )
    daily = app_client.get("/api/v1/habits/daily/2024-06-05").json()
    row = next(r for r in daily if r["habit_id"] == habit["id"])
    assert row["weekly_count"] == 2
    assert row["completed"] is True
