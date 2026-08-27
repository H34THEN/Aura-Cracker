"""Sync protocol API tests."""

from __future__ import annotations

import uuid


def _headers(token: str) -> dict:
    return {"Authorization": f"Bearer {token}"}


def test_sync_bootstrap_and_auth(server_client):
    client, token = server_client
    assert client.get("/api/v1/sync/bootstrap").status_code == 401
    boot = client.get("/api/v1/sync/bootstrap", headers=_headers(token)).json()
    assert boot["cursor"] == 0
    assert "habit" in boot["entity_types"]
    assert "workout_session" in boot["aggregate_entity_types"]


def test_push_pull_habit(server_client):
    client, token = server_client
    h = _headers(token)
    habit_id = str(uuid.uuid4())
    mutation_id = str(uuid.uuid4())
    push = client.post(
        "/api/v1/sync/push",
        headers=h,
        json={
            "mutations": [
                {
                    "mutation_id": mutation_id,
                    "entity_type": "habit",
                    "entity_id": habit_id,
                    "operation": "create",
                    "payload": {
                        "name": "Sync habit",
                        "measurement_type": "boolean",
                        "start_date": "2024-07-01",
                        "schedule_type": "daily",
                    },
                }
            ]
        },
    )
    assert push.status_code == 200
    result = push.json()["results"][0]
    assert result["status"] == "applied"
    cursor = push.json()["cursor"] > 0

    pull = client.post("/api/v1/sync/pull", headers=h, json={"cursor": 0, "limit": 50})
    changes = pull.json()["changes"]
    assert any(c["entity_id"] == habit_id for c in changes)

    replay = client.post(
        "/api/v1/sync/push",
        headers=h,
        json={
            "mutations": [
                {
                    "mutation_id": mutation_id,
                    "entity_type": "habit",
                    "entity_id": habit_id,
                    "operation": "create",
                    "payload": {"name": "Sync habit"},
                }
            ]
        },
    )
    assert replay.json()["results"][0]["status"] == "applied"


def test_revision_conflict(server_client):
    client, token = server_client
    h = _headers(token)
    created = client.post(
        "/api/v1/habits",
        headers=h,
        json={
            "name": "Conflict",
            "measurement_type": "boolean",
            "start_date": "2024-07-02",
            "schedule_type": "daily",
        },
    ).json()
    push = client.post(
        "/api/v1/sync/push",
        headers=h,
        json={
            "mutations": [
                {
                    "mutation_id": str(uuid.uuid4()),
                    "entity_type": "habit",
                    "entity_id": created["id"],
                    "operation": "update",
                    "base_revision": created["revision"],
                    "payload": {"name": "Server name"},
                }
            ]
        },
    ).json()
    assert push["results"][0]["status"] == "applied"
    stale = client.post(
        "/api/v1/sync/push",
        headers=h,
        json={
            "mutations": [
                {
                    "mutation_id": str(uuid.uuid4()),
                    "entity_type": "habit",
                    "entity_id": created["id"],
                    "operation": "update",
                    "base_revision": created["revision"],
                    "payload": {"name": "Stale"},
                }
            ]
        },
    ).json()
    assert stale["results"][0]["status"] == "conflict"


def test_tombstone_in_pull(server_client):
    client, token = server_client
    h = _headers(token)
    habit = client.post(
        "/api/v1/habits",
        headers=h,
        json={
            "name": "Delete me",
            "measurement_type": "boolean",
            "start_date": "2024-07-03",
            "schedule_type": "daily",
        },
    ).json()
    entry = client.post(
        f"/api/v1/habits/{habit['id']}/entries",
        headers=h,
        json={"log_date": "2024-07-03", "value": 1},
    ).json()
    boot = client.get("/api/v1/sync/bootstrap", headers=h).json()
    client.delete(
        f"/api/v1/habits/entries/{entry['id']}?revision={entry['revision']}",
        headers=h,
    )
    pull = client.post(
        "/api/v1/sync/pull",
        headers=h,
        json={"cursor": 0, "limit": 200},
    ).json()
    deletes = [c for c in pull["changes"] if c["operation"] == "delete"]
    assert any(c["entity_id"] == entry["id"] for c in deletes)


def test_pagination_no_skip(server_client):
    client, token = server_client
    h = _headers(token)
    for i in range(5):
        client.post(
            "/api/v1/habits",
            headers=h,
            json={
                "name": f"H{i}",
                "measurement_type": "boolean",
                "start_date": "2024-07-10",
                "schedule_type": "daily",
            },
        )
    seen = set()
    cursor = 0
    while True:
        page = client.post(
            "/api/v1/sync/pull", headers=h, json={"cursor": cursor, "limit": 2}
        ).json()
        for ch in page["changes"]:
            seen.add(ch["sequence"])
        if not page["has_more"]:
            break
        cursor = page["cursor"]
        assert cursor > 0
    assert len(seen) >= 5
