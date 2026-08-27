from backend.src.migrations.base import Migration
from backend.src.migrations.versions.v001_baseline import migration as m001
from backend.src.migrations.versions.v002_daily_core import migration as m002
from backend.src.migrations.versions.v003_sync_protocol import migration as m003

MIGRATIONS: list[Migration] = [m001, m002, m003]
