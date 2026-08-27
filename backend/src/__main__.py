"""Standalone Aura-Cracker server entrypoint.

Usage:

  cd /path/to/Aura-Cracker
  source backend/venv/bin/activate
  python -m backend.src

Configuration via environment (see backend/src/settings.py):

  AURA_HOST=127.0.0.1
  AURA_PORT=8000
  AURA_MODE=desktop-local|server
  AURA_DATA_DIR=/optional/path
  AURA_CORS_ORIGINS=http://localhost:5173,...
  AURA_API_TOKEN=...   # required when mode=server or non-loopback host

Default bind is loopback-only.
"""

from __future__ import annotations

import logging

import uvicorn

from backend.src.settings import get_settings


def main() -> None:
    settings = get_settings()
    logging.getLogger("AuraServer").info(
        "Starting Aura-Cracker server mode=%s host=%s port=%s auth_required=%s",
        settings.mode,
        settings.host,
        settings.port,
        settings.auth_required(),
    )
    if settings.auth_required() and not settings.api_token:
        raise SystemExit(
            "AURA_API_TOKEN is required when AURA_MODE=server or bind host is not loopback"
        )

    uvicorn.run(
        "backend.src.api.main:app",
        host=settings.host,
        port=settings.port,
        reload=False,
    )


if __name__ == "__main__":
    main()
