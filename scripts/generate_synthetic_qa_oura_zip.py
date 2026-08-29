#!/usr/bin/env python3
"""Generate synthetic Oura QA export ZIP for W6 cross-client parity testing."""

from __future__ import annotations

import argparse
import zipfile
from pathlib import Path

# Seven-day fingerprint from W6 handoff (2026-08-21 .. 2026-08-27)
DAYS = [
    ("2026-08-21", 62, 58, 91),
    ("2026-08-22", 71, 67, 84),
    ("2026-08-23", 78, 73, 76),
    ("2026-08-24", 83, 80, 82),
    ("2026-08-25", 91, 89, 88),
    ("2026-08-26", 68, 64, 70),
    ("2026-08-27", 86, 84, 79),
    ("2026-08-28", 86, 84, 79),
]

TARGET_DAY = "2026-08-27"
# Mirror canonical fingerprint on acceptance "today" so Android Today (LocalDate.now) can display Oura.
ACCEPTANCE_TODAY = "2026-08-28"
FINGERPRINT_DAYS = {TARGET_DAY, ACCEPTANCE_TODAY}
TARGET_STEPS = 9876
TARGET_ACTIVE_CAL = 456
TARGET_TOTAL_CAL = 2310


def write_csv(path: Path, header: str, rows: list[str]) -> None:
    path.write_text(header + "\n" + "\n".join(rows) + "\n", encoding="utf-8")


def build_export_dir(out_dir: Path) -> None:
    out_dir.mkdir(parents=True, exist_ok=True)

    sleep_rows = [
        f"sleep-{i};{day};{sleep}" for i, (day, sleep, _, _) in enumerate(DAYS, 1)
    ]
    write_csv(out_dir / "dailysleep.csv", "id;day;score", sleep_rows)

    readiness_rows = [
        f"ready-{i};{day};{ready}" for i, (day, _, ready, _) in enumerate(DAYS, 1)
    ]
    write_csv(out_dir / "dailyreadiness.csv", "id;day;score", readiness_rows)

    activity_rows = []
    for i, (day, _, _, activity) in enumerate(DAYS, 1):
        steps = TARGET_STEPS if day in FINGERPRINT_DAYS else 5000 + i * 111
        active_cal = TARGET_ACTIVE_CAL if day in FINGERPRINT_DAYS else 300 + i * 10
        total_cal = TARGET_TOTAL_CAL if day in FINGERPRINT_DAYS else 2000 + i * 20
        activity_rows.append(
            f"act-{i};{day};{activity};{steps};{active_cal};{total_cal}"
        )
    write_csv(
        out_dir / "dailyactivity.csv",
        "id;day;score;steps;active_calories;total_calories",
        activity_rows,
    )

    workout_rows = [
        "wo-1;2026-08-27;SYNTHETIC QA WALK;4321;321;walking"
    ]
    write_csv(
        out_dir / "workout.csv",
        "id;day;activity;distance;calories;type",
        workout_rows,
    )


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "-o",
        "--output",
        type=Path,
        default=Path("synthetic-qa-oura-2026-08-27.zip"),
    )
    args = parser.parse_args()

    staging = args.output.parent / ".synthetic_qa_staging"
    if staging.exists():
        import shutil

        shutil.rmtree(staging)
    build_export_dir(staging)

    with zipfile.ZipFile(args.output, "w", zipfile.ZIP_DEFLATED) as zf:
        for csv in staging.iterdir():
            zf.write(csv, arcname=csv.name)

    import shutil

    shutil.rmtree(staging)
    print(f"Wrote {args.output.resolve()}")


if __name__ == "__main__":
    main()
