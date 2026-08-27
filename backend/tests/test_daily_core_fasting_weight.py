"""Fasting and weight domain tests."""

from __future__ import annotations


def test_fasting_start_end_current(app_client):
    start = app_client.post(
        "/api/v1/fasting/start",
        json={
            "started_at": "2024-06-01T20:00:00Z",
            "timezone": "UTC",
            "preset_label": "16:8",
            "target_duration_seconds": 57600,
        },
    )
    assert start.status_code == 201
    current = app_client.get("/api/v1/fasting/current").json()
    assert current["is_active"] is True
    ended = app_client.post(
        "/api/v1/fasting/end",
        json={"revision": start.json()["revision"], "ended_at": "2024-06-02T12:00:00Z"},
    )
    assert ended.status_code == 200
    assert ended.json()["is_active"] is False
    assert app_client.get("/api/v1/fasting/current").json() is None


def test_only_one_active_fast(app_client):
    app_client.post(
        "/api/v1/fasting/start",
        json={"started_at": "2024-06-01T08:00:00Z", "timezone": "UTC"},
    )
    second = app_client.post(
        "/api/v1/fasting/start",
        json={"started_at": "2024-06-01T09:00:00Z", "timezone": "UTC"},
    )
    assert second.status_code == 409
    assert second.json()["code"] == "active_fast_exists"


def test_end_nonexistent_fast(app_client):
    res = app_client.post("/api/v1/fasting/end", json={"revision": 1})
    assert res.status_code == 404


def test_invalid_fast_interval(app_client):
    started = app_client.post(
        "/api/v1/fasting/start",
        json={"started_at": "2024-06-01T12:00:00Z", "timezone": "UTC"},
    ).json()
    bad = app_client.post(
        "/api/v1/fasting/end",
        json={
            "revision": started["revision"],
            "ended_at": "2024-06-01T08:00:00Z",
        },
    )
    assert bad.status_code == 422


def test_weight_normalization_and_trend(app_client):
    from datetime import date, timedelta

    today = date.today()
    created = app_client.post(
        "/api/v1/weight",
        json={
            "measured_at": f"{today.isoformat()}T08:00:00Z",
            "weight": 154,
            "unit": "lb",
            "timezone": "UTC",
        },
    ).json()
    assert created["weight_kg"] == 69.853

    for i in range(6):
        day = today - timedelta(days=6 - i)
        app_client.post(
            "/api/v1/weight",
            json={
                "measured_at": f"{day.isoformat()}T08:00:00Z",
                "weight": 70 + i * 0.1,
                "unit": "kg",
                "timezone": "UTC",
            },
        )
    trend = app_client.get("/api/v1/weight/trend").json()
    assert trend["latest_kg"] is not None
    assert trend["moving_average_7d_kg"] is not None
    assert trend["sample_count"] >= 6
