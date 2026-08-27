
import logging
import os
import shutil
import tempfile
import json
import traceback
from typing import List, Optional, Any
from datetime import date, datetime

from fastapi import APIRouter, Depends, HTTPException, Query, UploadFile, File, BackgroundTasks
from pydantic import BaseModel
from sqlalchemy.orm import Session
from sqlalchemy import select, func

# Constants and Configuration
from ..config import config_manager
from ..database import get_db, SessionLocal
from ..models import (
    Sleep, Activity, Readiness, Resilience, SleepSession, Workout, Meditation, 
    RingBattery, HeartRate, Temperature, RingConfiguration, Tag, CardiovascularAge
)
from .schemas import (
    DayDataResponse,
    SleepResponse, ActivityResponse, ReadinessResponse,
    SleepSessionResponse, WorkoutResponse, HeartRateResponse, 
    ResilienceResponse, TemperatureResponse, MeditationResponse
)
from ..ingestion import OuraParser
from ..automation import automator
from ..llm import DataAnalyst

# Logging
logger = logging.getLogger("API")

# Router Initialization
router = APIRouter()

# -----------------------------------------------------------------------------
# Data Models and request/response schemas
# -----------------------------------------------------------------------------

class ChatRequest(BaseModel):
    message: str
    history: List[dict] = []

class LoginRequest(BaseModel):
    email: str

class OTPRequest(BaseModel):
    otp: str
    action: Optional[str] = None  # optional: run | download | test


class AutomationConfig(BaseModel):
    email: str
    schedule_time: str
    is_active: bool
    headless: bool = True

class SettingsRequest(BaseModel):
    daily_sync_time: str
    email: Optional[str] = None

class Dashboard(BaseModel):
    id: str
    name: str
    widgets: List[Any]
    layout: List[Any]

class DashboardConfigRequest(BaseModel):
    dashboards: Optional[List[Dashboard]] = None
    activeDashboardId: Optional[str] = None
    layout: Optional[List[Any]] = None
    widgets: Optional[List[Any]] = None

class IngestRequest(BaseModel):
    file_path: str

# -----------------------------------------------------------------------------
# Background Tasks
# -----------------------------------------------------------------------------

async def run_full_sync_task(db_session_factory):
    """
    Executes the full synchronization process:
    1. Request export from Oura Cloud (via playwright).
    2. Wait for export generation.
    3. Download the export zip.
    4. Ingest data into the local SQLite database.
    """
    config_manager.update_status("Processing", message="Starting full sync...")
    try:
        # Create temp dir for the download
        with tempfile.TemporaryDirectory() as temp_dir:
            config_manager.update_status("Processing", message="Requesting and waiting for export (this may take hours)...")
            
            # This step blocks while waiting for Oura to generate the export
            result = await automator.request_new_export_and_download(temp_dir)
            
            # Handle OTP requirement
            if isinstance(result, dict) and result.get("status") == "otp_required":
                config_manager.update_status("Error", message="OTP required. Please login manually in settings.")
                logger.warning("Full sync failed: OTP required.")
                return

            zip_path = result
            
            # Process successfully downloaded file
            if zip_path and isinstance(zip_path, str):
                config_manager.update_status("Processing", message=f"Downloaded to {zip_path}. Ingesting...")
                logger.info(f"Full sync: Downloaded to {zip_path}. Ingesting...")
                
                # Ingest into Database
                db = db_session_factory()
                try:
                    parser = OuraParser(db)
                    parser.parse_zip(zip_path)
                    logger.info("Full sync: Ingestion complete.")
                    
                    now_str = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
                    config_manager.update_status("Idle", message="Sync and ingestion complete!", last_run=now_str)
                finally:
                    db.close()
            else:
                logger.error("Full sync failed: No file downloaded.")
                config_manager.update_status("Error", message="No file downloaded (timeout?)")
                
    except Exception as e:
        logger.error(f"Full sync task error: {e}")
        config_manager.update_status("Error", message=f"Sync failed: {e}")
    finally:
        await automator.cleanup()

# -----------------------------------------------------------------------------
# Chat / Advisor Endpoints
# -----------------------------------------------------------------------------

@router.post("/advisor/chat")
async def chat(request: ChatRequest):
    """
    Interacts with the AI Advisor (LangChain SQL Agent).
    """
    try:
        logger.info(f"Incoming Chat Request.")
        advisor = DataAnalyst()
            
        # Append latest user message to history references
        full_history = request.history + [{"role": "user", "content": request.message}]
        
        response = advisor.chat(full_history)
        return response
    except Exception as e:
        traceback.print_exc()
        raise HTTPException(status_code=500, detail=str(e))

# -----------------------------------------------------------------------------
# Automation & Authentication Endpoints
# -----------------------------------------------------------------------------

@router.post("/automation/start-login")
async def start_login(request: LoginRequest):
    """Initiates the login process via Playwright."""
    try:
        result = await automator.start_login(request.email)
        return result
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))

@router.post("/automation/submit-otp")
async def submit_otp(request: OTPRequest, background_tasks: BackgroundTasks):
    """
    Submits the OTP code to the active Playwright session.

    Optional ``action`` resumes background work after successful OTP:
    run | download | test. When omitted, OTP is accepted without resume
    (legacy Electron Settings behavior).
    """
    # Do not log OTP values
    logger.info("Received OTP submission (action=%s)", request.action)
    config_manager.update_status("Submitting OTP...")
    try:
        result = await automator.submit_otp(request.otp)
        if result.get("status") != "success":
            config_manager.update_status(f"OTP Error: {result.get('message')}")
            return {"status": "error", "message": result.get("message")}

        action = request.action
        if action == "run":
            from backend.src.api.main import run_ingestion_task

            config_manager.update_status("Login Successful! Resuming Full Run...")
            background_tasks.add_task(run_ingestion_task, force=True)
            return {
                "status": "success",
                "message": "OTP Accepted. Resuming full automation.",
            }
        if action == "download":
            from backend.src.api.main import run_download_existing_task

            config_manager.update_status("Login Successful! Resuming Download...")
            background_tasks.add_task(run_download_existing_task)
            return {
                "status": "success",
                "message": "OTP Accepted. Resuming download.",
            }
        if action == "test":
            config_manager.update_status("Login Successful! Session saved.")
            await automator.cleanup()
            return {"status": "success", "message": "OTP Accepted. Login verified."}

        config_manager.update_status("Login Successful!")
        return result
    except Exception as e:
        config_manager.update_status(f"OTP Error: {str(e)}")
        raise HTTPException(status_code=500, detail=str(e))


@router.get("/automation/status")
async def get_automation_status():
    """Returns the current automation configuration and status."""
    return config_manager.get_config()


@router.post("/automation/config")
async def update_automation_config(config: AutomationConfig):
    """Updates automation settings (email/schedule/active/headless)."""
    config_manager.update_config(
        email=config.email,
        schedule_time=config.schedule_time,
        is_active=config.is_active,
        headless=config.headless,
    )
    automator.email = config.email
    return {"status": "success", "message": "Configuration updated."}


@router.post("/automation/run-now")
async def run_automation(background_tasks: BackgroundTasks):
    """Manually triggers the full request+download+ingest flow."""
    from backend.src.api.main import run_ingestion_task

    logger.info("Manual automation trigger received.")
    config_manager.update_status("Starting manual run...")
    try:
        cfg = config_manager.get_config()
        await automator.initialize(headless=cfg.get("headless", False))
        automator.email = cfg.get("email", "")
        background_tasks.add_task(run_ingestion_task, force=True)
        return {"status": "started", "message": "Automation started."}
    except Exception as e:
        return {"status": "error", "message": str(e)}


@router.post("/automation/test-login")
async def test_login():
    """Tests login with current credentials (may return otp_required)."""
    try:
        config_manager.update_status("Testing Login...")
        cfg = config_manager.get_config()
        await automator.initialize(headless=cfg.get("headless", False))
        automator.email = cfg.get("email", "")
        res = await automator.login()
        if res and res.get("status") == "otp_required":
            config_manager.update_status("Waiting for OTP...")
            return {"status": "otp_required", "message": "OTP Required"}
        config_manager.update_status("Login Check Complete.")
        await automator.cleanup()
        return res
    except Exception as e:
        config_manager.update_status(f"Login Error: {str(e)}")
        return {"status": "error", "message": str(e)}


@router.post("/automation/download-latest")
async def download_latest_existing(background_tasks: BackgroundTasks):
    """Downloads the latest EXISTING export (if any). Does NOT request new."""
    from backend.src.api.main import run_download_existing_task

    background_tasks.add_task(run_download_existing_task)
    return {"status": "started", "message": "Checking for existing downloads..."}


@router.post("/automation/clear-session")
async def clear_session():
    """Clears the automation session (cookies/storage)."""
    try:
        cleared = await automator.clear_session()
        if cleared:
            config_manager.update_status("Session cleared.")
            return {
                "status": "success",
                "message": "Session cleared. Please login again.",
            }
        return {"status": "info", "message": "No session found to clear."}
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))

@router.post("/automation/request-export")
async def request_export(background_tasks: BackgroundTasks):
    """
    Starts the full export -> wait -> download -> ingest process in the background.
    """
    cfg = config_manager.get_config()
    if cfg.get("status") == "Processing":
        raise HTTPException(status_code=409, detail="Sync already in progress")
        
    background_tasks.add_task(run_full_sync_task, SessionLocal)
    return {"message": "Full sync started in background."}

@router.post("/automation/check-status")
async def check_status():
    """Returns the current automation status from the persistent config."""
    return config_manager.get_config()

@router.post("/automation/download")
async def download_export(db: Session = Depends(get_db)):
    """
    Attempts to download an *existing* export from Oura Cloud and ingest it.
    Does not request a new export generation.
    """
    try:
        with tempfile.TemporaryDirectory() as temp_dir:
            zip_path = await automator.download_existing_export(temp_dir)
            
            if isinstance(zip_path, dict) and zip_path.get("status") == "error":
                raise HTTPException(status_code=500, detail=f"Download failed: {zip_path.get('message')}")
            
            if not zip_path:
                raise HTTPException(status_code=500, detail="Download failed: Button not found or timeout.")

            # Ingest
            parser = OuraParser(db)
            parser.parse_zip(zip_path)
            
            return {"message": "Download and ingestion successful!"}
    except HTTPException as he:
        raise he
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))

# -----------------------------------------------------------------------------
# Settings Endpoints
# -----------------------------------------------------------------------------

@router.post("/settings")
async def save_settings(request: SettingsRequest):
    """Updates global application settings."""
    try:
        updates = {"schedule_time": request.daily_sync_time}
        if request.email is not None:
             updates["email"] = request.email
             
        config_manager.update_config(**updates)
        return {"message": "Settings saved"}
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))

@router.get("/settings")
async def get_settings():
    """Retrieves current application settings."""
    try:
        config = config_manager.get_config()
        return {
            "daily_sync_time": config.get("schedule_time", "09:00"),
            "email": config.get("email", "")
        }
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))

# -----------------------------------------------------------------------------
# Dashboard Configuration Endpoints
# -----------------------------------------------------------------------------

@router.get("/dashboard")
async def get_dashboard_config():
    """Retrieves the saved dashboard layout and widgets."""
    try:
        config = config_manager.get_config()
        return config.get("dashboard", {"dashboards": [], "activeDashboardId": None})
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))

@router.post("/dashboard")
async def save_dashboard_config(request: DashboardConfigRequest):
    """Saves the dashboard configuration."""
    try:
        update_data = {}
        if request.dashboards is not None:
            update_data["dashboards"] = [d.dict() for d in request.dashboards]
        if request.activeDashboardId is not None:
            update_data["activeDashboardId"] = request.activeDashboardId
        
        # Legacy fallback
        if request.layout is not None:
            update_data["layout"] = request.layout
        if request.widgets is not None:
            update_data["widgets"] = request.widgets

        config_manager.update_config(dashboard=update_data)
        return {"message": "Dashboard saved"}
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))

# -----------------------------------------------------------------------------
# Data Access Endpoints
# -----------------------------------------------------------------------------

@router.get("/days/{date_str}", response_model=DayDataResponse)
async def get_day_data(
    date_str: str, 
    include_details: bool = False,
    db: Session = Depends(get_db)
):
    """
    Retrieves comprehensive data for a specific day (YYYY-MM-DD).
    Includes summary metrics and optional time-series details.
    """
    try:
        target_date = datetime.strptime(date_str, "%Y-%m-%d").date()
        
        # Fetch daily summaries
        sleep = db.query(Sleep).filter(Sleep.day == target_date).first()
        activity = db.query(Activity).filter(Activity.day == target_date).first()
        readiness = db.query(Readiness).filter(Readiness.day == target_date).first()
        resilience = db.query(Resilience).filter(Resilience.day == target_date).first()
        cv_age = db.query(CardiovascularAge).filter(CardiovascularAge.day == target_date).first()
        
        # Fetch detailed components
        sleep_sessions = db.query(SleepSession).filter(SleepSession.day == target_date).all()
        workouts = db.query(Workout).filter(Workout.day == target_date).all()
        sessions = db.query(Meditation).filter(Meditation.day == target_date).all()
        
        # Fetch Ring Battery
        start_of_day = datetime.combine(target_date, datetime.min.time())
        end_of_day = datetime.combine(target_date, datetime.max.time())
        battery = db.query(RingBattery).filter(
            RingBattery.timestamp >= start_of_day,
            RingBattery.timestamp <= end_of_day
        ).order_by(RingBattery.timestamp).all()

        response_data = {
            "date": target_date,
            "sleep": sleep,
            "activity": activity,
            "readiness": readiness,
            "resilience": resilience,
            "cardiovascular_age": cv_age,
            "ring_battery": battery,
            "sleep_sessions": sleep_sessions,
            "workouts": workouts,
            "meditation": sessions
        }

        if include_details:
            def fetch_timeseries(model):
                return db.scalars(
                    select(model)
                    .where(model.timestamp >= start_of_day)
                    .where(model.timestamp <= end_of_day)
                    .order_by(model.timestamp)
                ).all()

            response_data["heart_rate"] = fetch_timeseries(HeartRate)
            response_data["temperature"] = fetch_timeseries(Temperature)
            
        # Pydantic will validate and serialize
        return response_data

    except ValueError:
        raise HTTPException(status_code=400, detail="Invalid date format. Use YYYY-MM-DD")
    except Exception as e:
        logger.error(f"Error fetching day data: {e}")
        raise HTTPException(status_code=500, detail=str(e))

@router.get("/query")
def query_data(
    path: str,
    start_date: Optional[date] = None,
    end_date: Optional[date] = None,
    db: Session = Depends(get_db)
):
    """
    Dynamic query endpoint for fetching specific metric trends over time.
    
    Path format: 
    - 'domain.field' (e.g., 'sleep.score')
    - 'domain.json_col.key' (e.g., 'sleep.contributors.deep_training')
    
    Returns: List of {date: ..., value: ...}
    """
    try:
        parts = path.split('.')
        if len(parts) < 2:
            raise HTTPException(status_code=400, detail="Invalid path format. Use 'domain.field' or 'domain.field.key'")
        
        domain = parts[0].lower()
        field = parts[1].lower()
        json_key = ".".join(parts[2:]) if len(parts) > 2 else None
        
        # Map domain name to SQLAlchemy Model
        model_map = {
            "sleep": Sleep,
            "activity": Activity,
            "readiness": Readiness,
            "resilience": Resilience,
            "cardiovascular_age": CardiovascularAge,
            "sleep_session": SleepSession,
            "workout": Workout,
            "meditation": Meditation,
            "ring_battery": RingBattery,
            "heart_rate": HeartRate,
            "temperature": Temperature,
            "ring_configuration": RingConfiguration,
            "tag": Tag
        }
        
        model = model_map.get(domain)
        if not model:
            raise HTTPException(status_code=400, detail=f"Unknown domain: {domain}")
            
        if not hasattr(model, field):
             raise HTTPException(status_code=400, detail=f"Unknown field: {field} in {domain}")
             
        column = getattr(model, field)
        
        # Construct Value Expression
        if json_key:
            # Extract value from JSON column
            value_expr = func.json_extract(column, f'$.{json_key}')
        else:
            value_expr = column

        # Determine Date Column (Day vs Timestamp)
        if domain in ['heart_rate', 'temperature', 'ring_battery']:
            date_col = model.timestamp
        else:
            date_col = model.day if hasattr(model, 'day') else model.timestamp
        
        query = select(date_col, value_expr).order_by(date_col)
        
        # Special filtering for Sleep Sessions
        if domain == 'sleep_session':
            query = query.where(SleepSession.type.in_(['long_sleep', 'sleep']))
            query = query.order_by(date_col, SleepSession.type.desc())
        
        # Apply Date Filters
        if start_date:
            if hasattr(date_col.type, 'python_type') and date_col.type.python_type == datetime:
                 query = query.where(date_col >= datetime.combine(start_date, datetime.min.time()))
            else:
                 query = query.where(date_col >= start_date)

        if end_date:
            if hasattr(date_col.type, 'python_type') and date_col.type.python_type == datetime:
                 query = query.where(date_col <= datetime.combine(end_date, datetime.max.time()))
            else:
                 query = query.where(date_col <= end_date)
            
        results = db.execute(query).all()
        
        # Format Results
        data = []
        for row in results:
            day_val = row[0]
            val = row[1]
            
            if isinstance(day_val, datetime):
                day_val = day_val.isoformat()
            
            data.append({"date": day_val, "value": val})
            
        return data

    except HTTPException as he:
        raise he
    except Exception as e:
        logger.error(f"Query Error: {e}")
        raise HTTPException(status_code=500, detail=str(e))


@router.get("/schema")
def get_schema():
    """
    Introspects the database models to return a schema definition.
    Useful for the frontend to build dynamic selectors.
    """

    
    model_map = {
        "sleep": Sleep,
        "activity": Activity,
        "readiness": Readiness,
        "resilience": Resilience,
        "cardiovascular_age": CardiovascularAge,
        "sleep_session": SleepSession,
        "workout": Workout,
        "meditation": Meditation,
        "ring_battery": RingBattery,
        "heart_rate": HeartRate,
        "temperature": Temperature,
        "ring_configuration": RingConfiguration,
        "tag": Tag
    }
    
    schema = {}
    
    try:
        for name, model in model_map.items():
            fields = []
            try:
                for col in model.__table__.columns:
                    if col.name == "id":
                        continue
                    
                    # Naive check for JSON columns
                    is_json = False
                    try:
                        type_str = str(col.type).upper()
                        is_json = 'JSON' in type_str
                    except:
                        pass
                    
                    fields.append({
                        "name": col.name,
                        "type": "json" if is_json else str(col.type),
                        "is_json": is_json
                    })
            except Exception as e:
                logger.error(f"Error inspecting model {name}: {e}")
                continue # Skip model if error
                
            schema[name] = fields
        

        return schema
    except Exception as e:
        logger.error(f"Schema Critical Error: {e}")
        traceback.print_exc()
        raise HTTPException(status_code=500, detail=str(e))

# -----------------------------------------------------------------------------
# Data Ingestion Endpoints (Uploads)
# -----------------------------------------------------------------------------

@router.post("/ingest/zip")
async def ingest_zip(file: UploadFile = File(...), db: Session = Depends(get_db)):
    """
    Endpoint for uploading and ingesting an Oura export ZIP file manually.
    """
    parser = OuraParser(db)
    try:
        with tempfile.NamedTemporaryFile(delete=False, suffix=".zip") as tmp_file:
            shutil.copyfileobj(file.file, tmp_file)
            tmp_path = tmp_file.name
            
        logger.info(f"Received ZIP file, saved to {tmp_path}")
        
        parser.parse_zip(tmp_path)
        os.remove(tmp_path)
        
        return {"message": "Ingestion successful"}
    except Exception as e:
        logger.error(f"Ingestion error: {e}")
        raise HTTPException(status_code=500, detail=str(e))
