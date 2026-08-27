"""Aura-Cracker application settings (env-driven).

Environment variables (all optional unless noted):

  AURA_MODE          desktop-local | server   (default: desktop-local)
  AURA_HOST          bind host                (default: 127.0.0.1)
  AURA_PORT          bind port                (default: 8000)
  AURA_DATA_DIR      override user data dir
  AURA_CORS_ORIGINS  comma-separated origins
  AURA_API_TOKEN     bearer token for server / non-loopback access
                     (required when mode=server and host is not loopback)

Never commit real tokens. Prefer a local `.env` that is gitignored.
"""

from __future__ import annotations

import ipaddress
from functools import lru_cache
from pathlib import Path
from typing import List, Literal, Optional

from pydantic import Field, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict

OperatingMode = Literal["desktop-local", "server"]

_DEFAULT_CORS = ",".join(
    [
        "http://localhost:5173",
        "http://127.0.0.1:5173",
        "http://localhost:4173",
        "http://127.0.0.1:4173",
        "http://localhost:3000",
        "http://127.0.0.1:3000",
        "null",  # Electron file:// / loadFile origin in some builds
    ]
)


class AppSettings(BaseSettings):
    model_config = SettingsConfigDict(
        env_prefix="AURA_",
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

    mode: OperatingMode = Field(default="desktop-local")
    host: str = Field(default="127.0.0.1")
    port: int = Field(default=8000, ge=1, le=65535)
    data_dir: Optional[Path] = Field(default=None)
    cors_origins: str = Field(default=_DEFAULT_CORS)
    api_token: Optional[str] = Field(default=None)

    @field_validator("data_dir", mode="before")
    @classmethod
    def _empty_data_dir(cls, v):
        if v is None or v == "":
            return None
        return v

    @field_validator("api_token", mode="before")
    @classmethod
    def _empty_token(cls, v):
        if v is None or v == "":
            return None
        return v

    def cors_origin_list(self) -> List[str]:
        return [o.strip() for o in self.cors_origins.split(",") if o.strip()]

    def is_loopback_bind(self) -> bool:
        host = self.host.strip().lower()
        if host in {"127.0.0.1", "localhost", "::1"}:
            return True
        try:
            return ipaddress.ip_address(host).is_loopback
        except ValueError:
            return False

    def auth_required(self) -> bool:
        """Token required for server mode or any non-loopback bind."""
        if self.mode == "server":
            return True
        return not self.is_loopback_bind()


@lru_cache
def get_settings() -> AppSettings:
    return AppSettings()


def reset_settings_cache() -> None:
    """Clear cached settings (tests)."""
    get_settings.cache_clear()
