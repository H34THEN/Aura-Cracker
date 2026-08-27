"""Daily Core domain errors mapped to HTTP responses."""

from __future__ import annotations


class DailyCoreError(Exception):
    """Base Daily Core error."""

    status_code = 400
    code = "daily_core_error"

    def __init__(self, message: str, *, details: dict | None = None):
        super().__init__(message)
        self.message = message
        self.details = details or {}


class NotFoundError(DailyCoreError):
    status_code = 404
    code = "not_found"


class ConflictError(DailyCoreError):
    status_code = 409
    code = "conflict"


class ValidationError(DailyCoreError):
    status_code = 422
    code = "validation_error"


class RevisionConflictError(ConflictError):
    code = "revision_conflict"

    def __init__(self, expected: int, actual: int):
        super().__init__(
            "Record was modified elsewhere; refresh and retry.",
            details={"expected_revision": expected, "actual_revision": actual},
        )


class ActiveFastConflictError(ConflictError):
    code = "active_fast_exists"

    def __init__(self):
        super().__init__("An active fast already exists for this profile.")
