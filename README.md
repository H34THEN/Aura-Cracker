<div align="center">
  <img src="frontend/public/icon.png" alt="Aura-Cracker Logo" width="128">
  <h1>Aura-Cracker</h1>
  <p><b>Local-first desktop app for importing and analyzing your own Oura export data.</b></p>

  ![Status](https://img.shields.io/badge/Status-Alpha-red)
</div>

---

Aura-Cracker is a privacy-oriented desktop application for working with **your own** Oura Ring data exports. Metrics stay on your machine in a local SQLite database unless you explicitly export or configure a non-local AI provider.

> [!NOTE]
> Aura-Cracker is independent and is **not affiliated with, associated with, or endorsed by Oura Health Oy**. Oura is a trademark of its respective owner. Use at your own risk. This software does not provide medical advice.

---

## Privacy model

- **Local-first / private-by-default**
- No telemetry, advertising trackers, or third-party analytics in this codebase
- No silent cloud uploads of health data
- Optional AI analysis defaults to **local Ollama** (`http://localhost:11434`)
- Cloud AI endpoints, if added later, must be explicit opt-in

---

## Features (inherited / experimental)

- Import Oura export ZIP files into a local SQLite database
- Optional Playwright-based automation against the Oura membership export flow (uses your account only)
- Customizable desktop dashboard (sleep, readiness, activity, and related metrics present in the export)
- Experimental local-LLM health analyst (Ollama)

> Most features remain experimental. Do not treat AI output as a diagnosis.

---

## Supported platforms

| Platform | Status (this fork) |
| --- | --- |
| Linux (AppImage / deb packaging configured) | Primary development target; AppImage packaging exercised |
| macOS | Upstream packaging exists; not re-verified here yet |
| Windows | Upstream notes “coming soon”; not verified here |

---

## Installation (development)

```bash
# 1. Clone
git clone https://github.com/H34THEN/Aura-Cracker.git
cd Aura-Cracker

# 2. Backend
cd backend
python -m venv venv
source venv/bin/activate  # Windows: venv\Scripts\activate
pip install -r requirements.txt

# 3. Frontend
cd ../frontend
npm ci
npm run dev
```

`npm run dev` starts Vite on port 5173 and Electron, which launches the FastAPI backend on `127.0.0.1:8000`.

### Standalone server

```bash
# from repo root, with backend venv active
python -m backend.src
```

Defaults to loopback (`127.0.0.1:8000`). See `docs/planning/configuration.md` for `AURA_*` env vars.
Server/non-loopback mode requires `AURA_API_TOKEN`. Health: `/api/health` and `/api/v1/health`.

### Manual ZIP import

Export from https://membership.ouraring.com/data-export and import the ZIP through the app settings/import UI.

---

## Production build (Linux)

```bash
cd frontend
npm ci
npm run build
# AppImage / deb artifacts are written under frontend/dist/
```

`npm run build` runs PyInstaller for the backend, builds the React UI, compiles Electron main, then packages with electron-builder.

---

## AI provider (Ollama)

Defaults (stored in the local app config):

- Host: `http://localhost:11434`
- Model: `llama3.1:latest`

Install and run [Ollama](https://ollama.com/) locally before using the advisor. Health data should not be sent off-machine unless you knowingly configure a non-local endpoint.

---

## Storage

Platform user-data directories:

- Linux: `~/.local/share/AuraCracker`
- macOS: `~/Library/Application Support/AuraCracker`
- Windows: `%APPDATA%\\AuraCracker`

Typical contents: SQLite database (`oura_database.db`), config/dashboard JSON, logs, Playwright browser cache.

---

## Upstream attribution

Aura-Cracker is derived from **[Cracked Oura](https://github.com/EIrno/Cracked-Oura)** by Elmo Ahorinta and contributors.

Original project: https://github.com/EIrno/Cracked-Oura

Git remotes for this fork:

- `origin` → `https://github.com/H34THEN/Aura-Cracker.git` (this project)
- `upstream` → `https://github.com/EIrno/Cracked-Oura.git` (do not push Aura-Cracker work here)

---

## Licensing

No project-level `LICENSE` file was present in the inherited upstream snapshot. Dependency licenses apply to third-party packages. Do not assume an open-source license for Aura-Cracker source until one is explicitly added with upstream permission and contributor agreement.

---

## Known limitations

- ESLint currently reports many pre-existing `@typescript-eslint/no-explicit-any` issues
- Backend flake8/black style debt is substantial; runtime is unaffected
- No automated test suite yet (`backend/tests` referenced by pytest config but empty/absent)
- Electron still uses `nodeIntegration: true` / `contextIsolation: false` (hardening planned)
- LLM analyst path historically resolved the SQLite file incorrectly relative to package layout (needs follow-up)
- README claims only what has been verified on Linux for this fork
