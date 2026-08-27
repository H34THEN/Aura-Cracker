"""UTC instants, local calendar dates, and IANA timezone helpers."""

from __future__ import annotations

from datetime import date, datetime, timezone
from zoneinfo import ZoneInfo


def utc_now() -> datetime:
    return datetime.now(timezone.utc)


def ensure_utc(value: datetime) -> datetime:
    if value.tzinfo is None:
        return value.replace(tzinfo=timezone.utc)
    return value.astimezone(timezone.utc)


def local_date_for_instant(instant: datetime, tz_name: str) -> date:
    tz = ZoneInfo(tz_name)
    return ensure_utc(instant).astimezone(tz).date()


def parse_local_date(value: str) -> date:
    return date.fromisoformat(value)


def isoformat_utc(value: datetime) -> str:
    return ensure_utc(value).isoformat()
