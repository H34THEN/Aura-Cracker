"""Aura-Cracker FastAPI application factory and lifespan."""

from __future__ import annotations

import asyncio
import logging
import os
from contextlib import asynccontextmanager
from datetime import datetime, timedelta

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles

from backend.src.api.auth import require_api_auth
from backend.src.api.routes import router as legacy_router
from backend.src.api.v1 import router as v1_router
from backend.src.automation import automator
from backend.src.config import config_manager
from backend.src.database import SessionLocal, configure_database, init_db
from backend.src.ingestion import OuraParser
from backend.src.paths import get_backend_log_path, get_user_data_dir
from backend.src.settings import get_settings

# Logging to user-data dir
_log_path = get_backend_log_path()
logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
    handlers=[logging.FileHandler(_log_path), logging.StreamHandler()],
)
logger = logging.getLogger("API")
logger.info("API Starting... Logging to %s", _log_path)


async def process_ingestion(zip_path: str):
    logger.info("Background worker: Downloaded to %s", zip_path)
    config_manager.update_status("Ingesting...")
    if SessionLocal is None:
        configure_database()
    assert SessionLocal is not None
    db = SessionLocal()
    try:
        parser = OuraParser(db)
        parser.parse_zip(zip_path)
        logger.info("Background worker: Ingestion successful.")
        now_str = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        config_manager.update_status("Idle", last_run=now_str)
    except Exception as e:
        logger.error("Background worker: Ingestion failed: %s", e)
        config_manager.update_status(f"Ingestion Failed: {str(e)}")
    finally:
        db.close()


async def run_download_existing_task():
    logger.info("Starting download existing task...")
    try:
        cfg = config_manager.get_config()
        if not automator._is_initialized:
            await automator.initialize(headless=cfg.get("headless", True))
        automator.email = cfg.get("email", "")
        save_dir = str(get_user_data_dir())
        result = await automator.download_existing_export(save_dir=save_dir)
        if isinstance(result, dict) and result.get("status") == "otp_required":
            config_manager.update_status("Waiting for OTP...")
            return
        if result:
            await process_ingestion(result)
        await automator.cleanup()
    except Exception as e:
        logger.error("Download task failed: %s", e)
        await automator.cleanup()


async def run_ingestion_task(force: bool = False):
    cfg = config_manager.get_config()
    if not force and not cfg.get("is_active", True):
        return

    logger.info("Background worker: Starting ingestion task...")
    config_manager.update_status("Starting...")
    try:
        config_manager.update_status("Initializing...")
        await automator.initialize(headless=cfg.get("headless", True))
        automator.email = cfg.get("email", "")

        login_res = await automator.login()
        if login_res and login_res.get("status") == "otp_required":
            config_manager.update_status("Waiting for OTP...")
            return

        config_manager.update_status("Running Automation...")
        result = await automator.request_new_export_and_download(
            save_dir=str(get_user_data_dir())
        )
        if isinstance(result, dict) and result.get("status") == "otp_required":
            config_manager.update_status("Waiting for OTP...")
            return

        if result:
            await process_ingestion(result)
        else:
            config_manager.update_status("Failed to download export.")
        await automator.cleanup()
    except Exception as e:
        logger.error("Background worker error: %s", e)
        config_manager.update_status(f"Error: {str(e)}")
        await automator.cleanup()


async def background_worker():
    logger.info("Background worker started.")
    while True:
        try:
            now = datetime.now()
            cfg = config_manager.get_config()
            schedule_time_str = cfg.get("schedule_time", "11:00")
            try:
                sh, sm = map(int, schedule_time_str.split(":"))
                run_today = now.replace(hour=sh, minute=sm, second=0, microsecond=0)
                next_run = (
                    run_today + timedelta(days=1) if now > run_today else run_today
                )
                config_manager.update_status(
                    cfg.get("status", "Idle"),
                    next_run=next_run.strftime("%Y-%m-%d %H:%M:%S"),
                )
                if now.hour == sh and now.minute == sm:
                    await run_ingestion_task()
                elif "Waiting" in cfg.get("status", "") and now.minute % 5 == 0:
                    logger.info("Background worker: Polling for export status...")
                    await run_ingestion_task()
            except Exception as e:
                logger.error("Scheduler error: %s", e)
            await asyncio.sleep(60)
        except Exception as e:
            logger.error("Background worker loop error: %s", e)
            await asyncio.sleep(60)


@asynccontextmanager
async def lifespan(app: FastAPI):
    init_db()
    cfg = config_manager.get_config()
    if cfg.get("status") not in ["Idle", "Error"]:
        logger.info("Startup: Resetting stuck status to Idle.")
        config_manager.update_status("Idle")
    task = asyncio.create_task(background_worker())
    yield
    task.cancel()
    try:
        await task
    except asyncio.CancelledError:
        pass


def create_app() -> FastAPI:
    settings = get_settings()
    application = FastAPI(
        title="Aura-Cracker API",
        description="API for accessing locally stored Oura Ring export data.",
        version="0.1.0",
        lifespan=lifespan,
    )

    origins = settings.cors_origin_list()
    # Never combine credentials with wildcard origins
    allow_credentials = "*" not in origins
    application.add_middleware(
        CORSMiddleware,
        allow_origins=origins if origins else ["http://localhost:5173"],
        allow_credentials=allow_credentials,
        allow_methods=["*"],
        allow_headers=["*"],
    )

    @application.get("/health")
    @application.get("/api/health")
    @application.get("/api/v1/health")
    async def health():
        """Unauthenticated liveness probe (no secrets)."""
        return {
            "status": "ok",
            "mode": settings.mode,
            "bind_loopback": settings.is_loopback_bind(),
            "auth_required": settings.auth_required(),
        }

    # Legacy routes (Electron) + versioned aliases share implementations
    application.include_router(legacy_router, prefix="/api")
    application.include_router(v1_router, prefix="/api/v1")

    # Protect non-health API routes when auth is required via dependency on routers
    # Applied inside route modules via Depends(require_api_auth) where needed.
    # Global gate for /api (except health) when auth_required:
    @application.middleware("http")
    async def auth_middleware(request, call_next):
        path = request.url.path
        if request.method == "OPTIONS":
            return await call_next(request)
        if path in {"/health", "/api/health", "/api/v1/health", "/docs", "/openapi.json", "/redoc"}:
            return await call_next(request)
        if path.startswith("/api"):
            settings_now = get_settings()
            if settings_now.auth_required():
                # Reuse dependency logic without FastAPI Depends injection
                from fastapi import HTTPException
                from fastapi.responses import JSONResponse

                auth = request.headers.get("Authorization", "")
                expected = settings_now.api_token
                if not expected:
                    return JSONResponse(
                        status_code=503,
                        content={"detail": "Server authentication is not configured"},
                    )
                if not auth.lower().startswith("bearer "):
                    return JSONResponse(
                        status_code=401,
                        content={"detail": "Missing bearer token"},
                        headers={"WWW-Authenticate": "Bearer"},
                    )
                token = auth.split(" ", 1)[1].strip()
                import hmac

                if not hmac.compare_digest(token.encode(), expected.encode()):
                    return JSONResponse(
                        status_code=401,
                        content={"detail": "Invalid bearer token"},
                        headers={"WWW-Authenticate": "Bearer"},
                    )
        return await call_next(request)

    # Daily Core structured errors
    from backend.src.daily_core.exceptions import DailyCoreError
    from backend.src.daily_core.routes import _error_response

    @application.exception_handler(DailyCoreError)
    async def daily_core_error_handler(request, exc: DailyCoreError):
        return _error_response(exc)

    # Optional static SPA (dev/packaged)
    current_dir = os.path.dirname(os.path.abspath(__file__))
    dist_dir = os.path.join(current_dir, "../../../frontend/dist")
    if os.path.exists(dist_dir):
        application.mount("/", StaticFiles(directory=dist_dir, html=True), name="static")

    # Silence unused import warning for require_api_auth (available for routes)
    _ = require_api_auth
    return application


app = create_app()


if __name__ == "__main__":
    import uvicorn
    import sys

    settings = get_settings()
    if getattr(sys, "frozen", False):
        uvicorn.run(app, host=settings.host, port=settings.port, reload=False)
    else:
        uvicorn.run(
            "backend.src.api.main:app",
            host=settings.host,
            port=settings.port,
            reload=True,
            reload_dirs=["backend"],
        )
