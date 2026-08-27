from backend.src.migrations.base import Migration
from backend.src.migrations.versions.v001_baseline import migration as m001

MIGRATIONS: list[Migration] = [m001]
