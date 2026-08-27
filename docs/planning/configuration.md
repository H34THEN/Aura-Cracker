# Configuration reference (W3)

All variables use the `AURA_` prefix.

| Variable | Default | Description |
|----------|---------|-------------|
| `AURA_MODE` | `desktop-local` | `desktop-local` or `server` |
| `AURA_HOST` | `127.0.0.1` | Bind host (loopback default) |
| `AURA_PORT` | `8000` | Bind port |
| `AURA_DATA_DIR` | platform user-data | Override data directory |
| `AURA_CORS_ORIGINS` | localhost Vite ports | Comma-separated allowed origins |
| `AURA_API_TOKEN` | unset | Bearer token (required in server / non-loopback) |

## Frontend (Vite)

| Variable | Default | Description |
|----------|---------|-------------|
| `VITE_API_BASE_URL` | `http://127.0.0.1:8000` | API base URL |
| `VITE_API_TOKEN` | unset | Optional bearer token |

## Standalone server

```bash
cd /path/to/Aura-Cracker
source backend/venv/bin/activate
python -m backend.src
```

## Linux user data

`~/.local/share/AuraCracker/` — database, config, logs, session, backups.
