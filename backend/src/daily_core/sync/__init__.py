"""Daily Core offline sync protocol (change feed + mutation ledger)."""

from backend.src.daily_core.sync.change_log import record_change

__all__ = ["record_change"]
