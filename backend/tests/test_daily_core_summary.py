"""Daily summary endpoint tests."""

from __future__ import annotations


def test_empty_daily_summary(app_client):
    res = app_client.get("/api/v1/daily/2024-01-01").json()
    assert res["date"] == "2024-01-01"
    assert res["oura"] is None
    assert res["habits"] == []
    assert res["nutrition"]["entry_count"] == 0
    assert res["fasting"] is None
    assert res["weight"] is None
    assert res["workouts"] == []


def test_partial_daily_summary(app_client):
    app_client.post(
        "/api/v1/habits",
        json={
            "name": "Stretch",
            "measurement_type": "boolean",
            "start_date": "2024-06-10",
            "schedule_type": "daily",
        },
    )
    app_client.post(
        "/api/v1/food-diary",
        json={
            "logged_at": "2024-06-10T12:00:00Z",
            "log_date": "2024-06-10",
            "timezone": "UTC",
            "food_name_snapshot": "Salad",
            "nutrient_snapshot": {"energy_kcal": 400},
            "serving_amount": 1,
            "serving_unit": "bowl",
        },
    )
    res = app_client.get("/api/v1/daily/2024-06-10").json()
    assert len(res["habits"]) == 1
    assert res["nutrition"]["totals"]["energy_kcal"] == 400
    assert res["oura"] is None


def test_daily_summary_with_oura(app_client, data_dir):
    from datetime import date

    from backend.src.database import SessionLocal
    from backend.src.models import Activity, Sleep

    assert SessionLocal is not None
    oura_day = date(2099, 6, 11)
    db = SessionLocal()
    try:
        db.query(Sleep).filter(Sleep.day == oura_day).delete()
        db.query(Activity).filter(Activity.day == oura_day).delete()
        db.add(Sleep(id="s-test", day=oura_day, score=82))
        db.add(Activity(id="a-test", day=oura_day, score=75, steps=8000))
        db.commit()
    finally:
        db.close()

    res = app_client.get("/api/v1/daily/2099-06-11").json()
    assert res["oura"]["sleep_score"] == 82
    assert res["oura"]["steps"] == 8000


def test_daily_core_not_on_legacy_api(app_client):
    """New domains are v1-only."""
    assert app_client.get("/api/habits").status_code == 404
    assert app_client.get("/api/v1/habits").status_code == 200


def test_server_mode_requires_auth(server_client):
    client, token = server_client
    assert client.get("/api/v1/habits").status_code == 401
    ok = client.get("/api/v1/habits", headers={"Authorization": f"Bearer {token}"})
    assert ok.status_code == 200
