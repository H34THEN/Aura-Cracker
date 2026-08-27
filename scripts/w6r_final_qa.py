#!/usr/bin/env python3
"""W6R-FINAL acceptance helper — uses the same /api/v1 contract as the React desktop client.

Reads bearer token from android/local.properties (gitignored). Does not print secrets.
"""

from __future__ import annotations

import json
import os
import sys
import urllib.error
import urllib.request
from pathlib import Path
from typing import Any

REPO = Path(__file__).resolve().parents[1]
LOCAL_PROPS = REPO / "android" / "local.properties"
BASE = os.environ.get("W6R_API_BASE", "http://127.0.0.1:8000")


def load_token() -> str:
    if not LOCAL_PROPS.exists():
        sys.exit(f"missing {LOCAL_PROPS}")
    for line in LOCAL_PROPS.read_text(encoding="utf-8").splitlines():
        if line.startswith("AURA_DEV_API_TOKEN="):
            return line.split("=", 1)[1].strip()
    sys.exit("AURA_DEV_API_TOKEN not set in android/local.properties")


def api(method: str, path: str, body: dict | None = None, token: str | None = None) -> Any:
    token = token or load_token()
    url = f"{BASE}{path}"
    data = None
    headers = {"Authorization": f"Bearer {token}", "Accept": "application/json"}
    if body is not None:
        data = json.dumps(body).encode("utf-8")
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            raw = resp.read()
            if not raw:
                return None
            return json.loads(raw.decode("utf-8"))
    except urllib.error.HTTPError as exc:
        detail = exc.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"{method} {path} -> HTTP {exc.code}: {detail}") from exc


def list_habits() -> list[dict]:
    return api("GET", "/api/v1/habits?status=active")


def create_habit(name: str, measurement_type: str = "boolean") -> dict:
    from datetime import date

    return api(
        "POST",
        "/api/v1/habits",
        {
            "name": name,
            "measurement_type": measurement_type,
            "schedule_type": "daily",
            "start_date": date.today().isoformat(),
        },
    )


def update_habit(habit_id: str, revision: int, **fields: Any) -> dict:
    return api(
        "PATCH",
        f"/api/v1/habits/{habit_id}",
        {"revision": revision, **fields},
    )


def get_daily(date_str: str) -> dict:
    return api("GET", f"/api/v1/daily/{date_str}")


def sync_pull(cursor: int = 0) -> dict:
    return api("POST", "/api/v1/sync/pull", {"cursor": cursor, "limit": 100})


def list_habit_entries(date_str: str | None = None) -> list[dict]:
    from datetime import date

    d = date_str or date.today().isoformat()
    return api("GET", f"/api/v1/habits/daily/{d}")


def patch_habit(habit_id: str, revision: int, name: str) -> dict:
    return update_habit(habit_id, revision, name=name)


def upload_oura_zip(zip_path: str) -> dict:
    import mimetypes
    from pathlib import Path

    path = Path(zip_path)
    token = load_token()
    boundary = "----WebKitFormBoundaryW6RQA"
    body = (
        f"--{boundary}\r\n"
        f'Content-Disposition: form-data; name="file"; filename="{path.name}"\r\n'
        f"Content-Type: {mimetypes.guess_type(path.name)[0] or 'application/zip'}\r\n\r\n"
    ).encode("utf-8") + path.read_bytes() + f"\r\n--{boundary}--\r\n".encode("utf-8")
    req = urllib.request.Request(
        f"{BASE}/api/upload-zip",
        data=body,
        headers={
            "Authorization": f"Bearer {token}",
            "Content-Type": f"multipart/form-data; boundary={boundary}",
        },
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=120) as resp:
        return json.loads(resp.read().decode("utf-8"))


def main() -> None:
    cmd = sys.argv[1] if len(sys.argv) > 1 else "health"
    if cmd == "health":
        print(json.dumps(api("GET", "/api/v1/health"), indent=2))
    elif cmd == "list-habits":
        print(json.dumps(list_habits(), indent=2))
    elif cmd == "create-habit":
        name = sys.argv[2]
        print(json.dumps(create_habit(name), indent=2))
    elif cmd == "daily":
        print(json.dumps(get_daily(sys.argv[2]), indent=2))
    elif cmd == "sync-pull":
        cursor = int(sys.argv[2]) if len(sys.argv) > 2 else 0
        data = sync_pull(cursor)
        summary = {
            "cursor": data.get("cursor"),
            "has_more": data.get("has_more"),
            "change_count": len(data.get("changes", [])),
            "entity_types": sorted({c.get("entity_type") for c in data.get("changes", [])}),
        }
        print(json.dumps(summary, indent=2))
    elif cmd == "habit-daily":
        date_str = sys.argv[2] if len(sys.argv) > 2 else None
        print(json.dumps(list_habit_entries(date_str), indent=2))
    elif cmd == "patch-habit":
        habit_id, revision, name = sys.argv[2], int(sys.argv[3]), sys.argv[4]
        print(json.dumps(patch_habit(habit_id, revision, name), indent=2))
    elif cmd == "upload-oura":
        print(json.dumps(upload_oura_zip(sys.argv[2]), indent=2))
    else:
        sys.exit(f"unknown command: {cmd}")


if __name__ == "__main__":
    main()
