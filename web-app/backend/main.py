"""Production FastAPI backend for the white-labeled Solo-1 Speech Enhancement Studio."""

from __future__ import annotations

import json
import os
import shutil
import subprocess
import sys
import tempfile
import time
import uuid
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Dict, List, Literal, Optional

import numpy as np
import soundfile as sf
from fastapi import FastAPI, File, Form, HTTPException, Request, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import FileResponse, JSONResponse, StreamingResponse
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel, Field

# Resolve Model/src so solo1 imports cleanly regardless of working directory
BACKEND_DIR = Path(__file__).resolve().parent
WEB_APP_DIR = BACKEND_DIR.parent
MODEL_ROOT = WEB_APP_DIR.parent
SRC_DIR = MODEL_ROOT / "src"
if str(SRC_DIR) not in sys.path:
    sys.path.insert(0, str(SRC_DIR))

os.environ.setdefault("SOLO1_WEIGHTS_DIR", str(MODEL_ROOT / "weights" / "onnx"))

from solo1.config import (  # noqa: E402
    ChannelMode,
    EnhancementOptions,
    MasteringConfig,
    MasteringProfile,
    ModelConstants as MC,
    Variant,
)
from solo1.dsp import measure_lufs, measure_true_peak_dbfs, resample_audio  # noqa: E402
from solo1.engine import Solo1Enhancer  # noqa: E402

BRAND_CONFIG_PATH = BACKEND_DIR / "brand.config.json"
SESSIONS_DIR = BACKEND_DIR / "sessions_data"
SESSIONS_DIR.mkdir(parents=True, exist_ok=True)
FRONTEND_DIST_DIR = WEB_APP_DIR / "frontend" / "dist"


class BrandConfig(BaseModel):
    brandName: str = Field(default="Solo Studio", min_length=1, max_length=60)
    tagline: str = Field(default="Full-Band Edge Speech Enhancement", max_length=120)
    monogram: str = Field(default="Solo", min_length=1, max_length=6)
    logoUrl: str = Field(default="", max_length=512)
    seedColor: str = Field(default="#4E3FE0", pattern=r"^#[0-9A-Fa-f]{6}$")
    themeMode: Literal["light", "dark"] = "light"
    supportUrl: str = Field(default="https://asimovsuperintelligence.ai/docs/solo-1", max_length=512)
    showModelBadge: bool = True
    modelLabel: str = Field(default="Solo-1 48kHz Engine", max_length=60)


@dataclass
class SessionRecord:
    id: str
    filename: str
    created_at: float
    variant: str
    profile: str
    channel_mode: str
    duration_sec: float
    input_sample_rate: int
    input_channels: int
    output_channels: int
    input_lufs: float
    output_lufs: float
    input_true_peak_dbfs: float
    output_true_peak_dbfs: float
    model_predict_sec: float
    total_sec: float
    realtime_factor: float
    input_peaks: List[float]
    output_peaks: List[float]
    original_path: str
    enhanced_path: str
    active: bool = True


_ENHANCERS: Dict[Variant, Solo1Enhancer] = {}
_SESSIONS: Dict[str, SessionRecord] = {}
_PENDING_DELETES: set[str] = set()


def _sweep_pending_deletes() -> None:
    for p_str in list(_PENDING_DELETES):
        try:
            Path(p_str).unlink(missing_ok=True)
            _PENDING_DELETES.discard(p_str)
        except PermissionError:
            pass


def _safe_unlink(path_str: str) -> None:
    p = Path(path_str)
    for attempt in range(4):
        try:
            p.unlink(missing_ok=True)
            _PENDING_DELETES.discard(path_str)
            return
        except PermissionError:
            if attempt < 3:
                time.sleep(0.05)
    _PENDING_DELETES.add(path_str)


def get_enhancer(variant: Variant) -> Solo1Enhancer:
    if variant not in _ENHANCERS:
        _ENHANCERS[variant] = Solo1Enhancer(variant=variant)
    return _ENHANCERS[variant]


def load_brand_config() -> BrandConfig:
    if BRAND_CONFIG_PATH.is_file():
        try:
            data = json.loads(BRAND_CONFIG_PATH.read_text(encoding="utf-8"))
            return BrandConfig(**data)
        except Exception:
            pass
    return BrandConfig()


def save_brand_config(cfg: BrandConfig) -> BrandConfig:
    BRAND_CONFIG_PATH.write_text(cfg.model_dump_json(indent=2), encoding="utf-8")
    return cfg


def compute_waveform_peaks(audio_ct: np.ndarray, bins: int = 160) -> List[float]:
    """Compute normalized [0..1] peak envelope across channels for canvas rendering."""
    if audio_ct.size == 0:
        return [0.0] * bins
    mono = np.mean(np.abs(audio_ct), axis=0)
    total = mono.shape[0]
    if total < bins:
        padded = np.pad(mono, (0, bins - total))
        return [round(float(v), 4) for v in padded]
    step = total // bins
    trimmed = mono[: step * bins].reshape(bins, step)
    peaks = np.max(trimmed, axis=1)
    max_val = float(np.max(peaks))
    if max_val > 1e-6:
        peaks = np.clip(peaks / max(max_val, 0.25), 0.0, 1.0)
    return [round(float(v), 4) for v in peaks]


def decode_audio_bytes(raw_bytes: bytes, suffix: str) -> tuple[np.ndarray, int]:
    """Decode uploaded audio bytes to [C, T] float32 + sample rate, falling back to ffmpeg."""
    with tempfile.NamedTemporaryFile(delete=False, suffix=suffix or ".wav") as tmp:
        tmp.write(raw_bytes)
        tmp_path = Path(tmp.name)

    wav_fallback: Optional[Path] = None
    try:
        try:
            data, sr = sf.read(str(tmp_path), dtype="float32", always_2d=True)
            return data.T, int(sr)
        except Exception:
            ffmpeg = shutil.which("ffmpeg")
            if not ffmpeg:
                raise HTTPException(
                    status_code=415,
                    detail="Unsupported audio container and ffmpeg is unavailable for transcoding.",
                )
            wav_fallback = tmp_path.with_suffix(".decoded.wav")
            proc = subprocess.run(
                [ffmpeg, "-y", "-i", str(tmp_path), "-acodec", "pcm_f32le", "-ar", "48000", str(wav_fallback)],
                capture_output=True,
                text=True,
                timeout=60,
            )
            if proc.returncode != 0:
                raise HTTPException(status_code=400, detail=f"Audio decode failed: {proc.stderr[-240:]}")
            data, sr = sf.read(str(wav_fallback), dtype="float32", always_2d=True)
            return data.T, int(sr)
    finally:
        tmp_path.unlink(missing_ok=True)
        if wav_fallback is not None:
            wav_fallback.unlink(missing_ok=True)


def build_mastering_config(
    profile: str,
    custom_lufs: Optional[float],
    true_peak_db: float,
    balance_channels: bool,
) -> MasteringConfig:
    prof_lower = profile.lower()
    if prof_lower == "disabled":
        return MasteringConfig.disabled()
    if prof_lower == "custom":
        target = -16.0 if custom_lufs is None else float(np.clip(custom_lufs, -36.0, -6.0))
        return MasteringConfig(
            target_lufs=target,
            true_peak_ceiling_dbfs=float(np.clip(true_peak_db, -6.0, -0.1)),
            balance_channels_lufs=balance_channels,
        )
    profile_map = {
        "intimate": MasteringProfile.INTIMATE,
        "presence": MasteringProfile.PRESENCE,
        "cinema": MasteringProfile.CINEMA,
    }
    if prof_lower not in profile_map:
        raise HTTPException(status_code=422, detail=f"Unknown mastering profile: {profile}")
    return MasteringConfig.from_profile(
        profile_map[prof_lower],
        true_peak_ceiling_dbfs=float(np.clip(true_peak_db, -6.0, -0.1)),
        balance_channels_lufs=balance_channels,
    )


def session_to_public(rec: SessionRecord) -> dict:
    payload = asdict(rec)
    payload.pop("original_path", None)
    payload.pop("enhanced_path", None)
    payload["originalUrl"] = f"/api/sessions/{rec.id}/audio/original"
    payload["enhancedUrl"] = f"/api/sessions/{rec.id}/audio/enhanced"
    return payload


app = FastAPI(title="Solo-1 White-Label Studio API", version="1.0.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.on_event("startup")
def warm_default_model() -> None:
    try:
        get_enhancer(Variant.DIRECT)
    except Exception:
        pass


@app.get("/favicon.ico", include_in_schema=False)
def favicon():
    svg = (
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 32 32">'
        '<rect width="32" height="32" rx="8" fill="#4E3FE0"/>'
        '<rect x="6" y="12" width="3" height="8" rx="1.5" fill="#FFFFFF"/>'
        '<rect x="11" y="8" width="3" height="16" rx="1.5" fill="#F3CB5B"/>'
        '<rect x="16" y="6" width="3" height="20" rx="1.5" fill="#FFFFFF"/>'
        '<rect x="21" y="10" width="3" height="12" rx="1.5" fill="#EA4E89"/>'
        '</svg>'
    )
    return StreamingResponse(iter([svg.encode("utf-8")]), media_type="image/svg+xml")


@app.get("/api/health")
def health() -> dict:
    weights_dir = Path(os.environ["SOLO1_WEIGHTS_DIR"])
    variants = [v.value for v in Variant if (weights_dir / f"solo-1-{v.value}.onnx").is_file()]
    return {
        "status": "ready" if variants else "weights_missing",
        "sampleRate": MC.SAMPLE_RATE,
        "chunkFrames": MC.CHUNK_FRAMES,
        "availableVariants": variants,
        "ffmpegAvailable": shutil.which("ffmpeg") is not None,
    }


@app.get("/api/brand")
def get_brand() -> BrandConfig:
    return load_brand_config()


@app.put("/api/brand")
def update_brand(cfg: BrandConfig) -> BrandConfig:
    return save_brand_config(cfg)


@app.get("/api/sessions")
def list_sessions() -> dict:
    ordered = sorted(_SESSIONS.values(), key=lambda s: s.created_at, reverse=True)
    return {"sessions": [session_to_public(s) for s in ordered]}


@app.patch("/api/sessions/{session_id}/toggle")
def toggle_session(session_id: str) -> dict:
    rec = _SESSIONS.get(session_id)
    if not rec:
        raise HTTPException(status_code=404, detail="Session not found")
    rec.active = not rec.active
    return session_to_public(rec)


@app.delete("/api/sessions/{session_id}")
def delete_session(session_id: str) -> dict:
    _sweep_pending_deletes()
    rec = _SESSIONS.pop(session_id, None)
    if not rec:
        raise HTTPException(status_code=404, detail="Session not found")
    _safe_unlink(rec.original_path)
    _safe_unlink(rec.enhanced_path)
    return {"deleted": session_id}


@app.post("/api/enhance")
async def enhance_audio(
    file: UploadFile = File(...),
    variant: str = Form("direct"),
    profile: str = Form("intimate"),
    custom_lufs: Optional[float] = Form(None),
    true_peak_db: float = Form(-1.0),
    channel_mode: str = Form("mono"),
    balance_channels: bool = Form(False),
) -> JSONResponse:
    try:
        v_enum = Variant(variant.lower())
    except ValueError:
        raise HTTPException(status_code=422, detail=f"Invalid variant '{variant}'. Use 'direct' or 'organic'.")

    try:
        ch_enum = ChannelMode(channel_mode.lower())
    except ValueError:
        raise HTTPException(status_code=422, detail=f"Invalid channel_mode '{channel_mode}'. Use 'mono' or 'preserve'.")

    raw_bytes = await file.read()
    if not raw_bytes:
        raise HTTPException(status_code=400, detail="Uploaded audio file is empty.")

    orig_name = file.filename or "recording.wav"
    suffix = Path(orig_name).suffix or ".wav"
    audio_ct, input_sr = decode_audio_bytes(raw_bytes, suffix)

    if audio_ct.shape[1] == 0:
        raise HTTPException(status_code=400, detail="Audio stream contains zero samples.")

    mastering_cfg = build_mastering_config(profile, custom_lufs, true_peak_db, balance_channels)
    options = EnhancementOptions(channel_mode=ch_enum, mastering=mastering_cfg)

    # Measure input loudness & peaks at 48 kHz for accurate A/B telemetry
    input_48k = resample_audio(audio_ct, input_sr, MC.SAMPLE_RATE)
    if ch_enum == ChannelMode.MONO and input_48k.shape[0] > 1:
        input_48k_eval = np.mean(input_48k, axis=0, keepdims=True, dtype=np.float32)
    else:
        input_48k_eval = input_48k

    input_lufs = measure_lufs(input_48k_eval, MC.SAMPLE_RATE)
    input_tp = measure_true_peak_dbfs(input_48k_eval)

    enhancer = get_enhancer(v_enum)
    result = enhancer.enhance_array(audio_ct, sample_rate=input_sr, options=options)

    session_id = uuid.uuid4().hex[:12]
    orig_wav_path = SESSIONS_DIR / f"{session_id}_original.wav"
    enh_wav_path = SESSIONS_DIR / f"{session_id}_enhanced.wav"

    # Write sample-aligned 48 kHz WAVs for crisp A/B playback and download
    sf.write(str(orig_wav_path), input_48k_eval.T, MC.SAMPLE_RATE, subtype="FLOAT")
    sf.write(str(enh_wav_path), result.audio.T, result.sample_rate, subtype="PCM_24")

    rec = SessionRecord(
        id=session_id,
        filename=orig_name,
        created_at=time.time(),
        variant=v_enum.value,
        profile=profile.lower(),
        channel_mode=ch_enum.value,
        duration_sec=round(result.duration_sec, 3),
        input_sample_rate=input_sr,
        input_channels=int(audio_ct.shape[0]),
        output_channels=result.channels,
        input_lufs=round(float(input_lufs), 2),
        output_lufs=round(float(result.measured_lufs), 2),
        input_true_peak_dbfs=round(float(input_tp), 2),
        output_true_peak_dbfs=round(float(result.measured_true_peak_dbfs), 2),
        model_predict_sec=round(float(result.model_predict_sec), 3),
        total_sec=round(float(result.total_sec), 3),
        realtime_factor=round(float(result.realtime_factor), 2),
        input_peaks=compute_waveform_peaks(input_48k_eval),
        output_peaks=compute_waveform_peaks(result.audio),
        original_path=str(orig_wav_path),
        enhanced_path=str(enh_wav_path),
        active=True,
    )
    _SESSIONS[session_id] = rec
    return JSONResponse(session_to_public(rec))


@app.get("/api/sessions/{session_id}/audio/{kind}")
def stream_session_audio(session_id: str, kind: Literal["original", "enhanced"], request: Request, download: bool = False):
    rec = _SESSIONS.get(session_id)
    if not rec:
        raise HTTPException(status_code=404, detail="Session not found")

    path = Path(rec.original_path if kind == "original" else rec.enhanced_path)
    if not path.is_file():
        raise HTTPException(status_code=404, detail="Audio file missing from disk")

    if download:
        stem = Path(rec.filename).stem
        out_name = f"{stem}_{rec.variant}_{rec.profile}_{kind}.wav"
        return FileResponse(path=str(path), media_type="audio/wav", filename=out_name)

    file_size = path.stat().st_size
    range_header = request.headers.get("range")
    if range_header and range_header.startswith("bytes="):
        parts = range_header.replace("bytes=", "").split("-")
        start = int(parts[0]) if parts[0] else 0
        end = int(parts[1]) if len(parts) > 1 and parts[1] else file_size - 1
        end = min(end, file_size - 1)
        length = end - start + 1

        with open(path, "rb") as f:
            f.seek(start)
            chunk_bytes = f.read(length)

        headers = {
            "Content-Range": f"bytes {start}-{end}/{file_size}",
            "Accept-Ranges": "bytes",
            "Content-Length": str(len(chunk_bytes)),
        }
        return StreamingResponse(iter([chunk_bytes]), status_code=206, media_type="audio/wav", headers=headers)

    return FileResponse(path=str(path), media_type="audio/wav", headers={"Accept-Ranges": "bytes"})


if FRONTEND_DIST_DIR.is_dir():
    app.mount("/", StaticFiles(directory=str(FRONTEND_DIST_DIR), html=True), name="frontend")
