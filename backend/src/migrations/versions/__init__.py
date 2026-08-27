from backend.src.migrations.base import Migration
from backend.src.migrations.versions.v001_baseline import migration as m001
from backend.src.migrations.versions.v002_daily_core import migration as m002

MIGRATIONS: list[Migration] = [m001, m002]
