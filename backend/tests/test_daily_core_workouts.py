"""Exercise and workout logging tests."""

from __future__ import annotations


def _workout(client, session_type, exercises):
    return client.post(
        "/api/v1/workouts",
        json={
            "started_at": "2024-06-01T10:00:00Z",
            "log_date": "2024-06-01",
            "timezone": "UTC",
            "session_type": session_type,
            "exercises": exercises,
        },
    )


def test_strength_workout_roundtrip(app_client):
    ex = app_client.post(
        "/api/v1/exercises",
        json={
            "name": "Back Squat",
            "exercise_type": "strength",
            "videos": [
                {
                    "url": "https://example.com/squat",
                    "provider_type": "youtube",
                    "title": "Squat demo",
                }
            ],
        },
    ).json()
    session = _workout(
        app_client,
        "strength",
        [
            {
                "exercise_id": ex["id"],
                "exercise_name": "Back Squat",
                "sets": [
                    {"reps": 5, "load_kg": 100, "order_index": 0},
                    {"reps": 5, "load_kg": 105, "order_index": 1},
                ],
            }
        ],
    ).json()
    fetched = app_client.get(f"/api/v1/workouts/{session['id']}").json()
    assert len(fetched["exercises"]) == 1
    assert len(fetched["exercises"][0]["sets"]) == 2
    assert fetched["exercises"][0]["sets"][1]["load_kg"] == 105


def test_cardio_workout(app_client):
    session = _workout(
        app_client,
        "cardio",
        [
            {
                "exercise_name": "Treadmill run",
                "sets": [{"duration_seconds": 1800, "distance_m": 5000}],
            }
        ],
    ).json()
    fetched = app_client.get(f"/api/v1/workouts/{session['id']}").json()
    assert fetched["exercises"][0]["sets"][0]["distance_m"] == 5000


def test_mobility_workout(app_client):
    session = _workout(
        app_client,
        "mobility",
        [
            {
                "exercise_name": "Hip flow",
                "sets": [{"duration_seconds": 600}],
            }
        ],
    ).json()
    assert session["status"] == "in_progress"


def test_bodyweight_workout(app_client):
    ex = app_client.post(
        "/api/v1/exercises",
        json={
            "name": "Push-up",
            "exercise_type": "bodyweight",
            "is_bodyweight": True,
        },
    ).json()
    session = _workout(
        app_client,
        "bodyweight",
        [
            {
                "exercise_id": ex["id"],
                "exercise_name": "Push-up",
                "sets": [{"reps": 20}, {"reps": 15}],
            }
        ],
    ).json()
    complete = app_client.post(
        f"/api/v1/workouts/{session['id']}/complete?revision={session['revision']}"
    ).json()
    assert complete["status"] == "completed"
