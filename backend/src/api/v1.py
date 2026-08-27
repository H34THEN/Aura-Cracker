"""Versioned API surface (`/api/v1`).

Handlers are defined once in ``routes.py`` and mounted under both
``/api`` (legacy Electron) and ``/api/v1`` (shared clients).
This module exists so documentation and imports can point at the
versioned entry explicitly.
"""

from backend.src.api.routes import router as _legacy_handlers

# Re-export the same router object; main.py mounts it with prefix=/api/v1.
router = _legacy_handlers
