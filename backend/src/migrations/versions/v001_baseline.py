from backend.src.migrations.base import Migration
from sqlalchemy.engine import Connection


def upgrade(conn: Connection) -> None:
    # Baseline: tables are created by Base.metadata.create_all before migrations.
    return None


migration = Migration(
    version=1,
    description="baseline: Aura-Cracker Oura schema (create_all + version stamp)",
    upgrade=upgrade,
)
