"""Solo-1 inference engine by Asimov Super Intelligence."""

from __future__ import annotations

import io
import os
import time
from dataclasses import dataclass
from pathlib import Path
from typing import Optional, Sequence, Tuple, Union

import numpy as np
import onnxruntime as ort
import soundfile as sf

from solo1.config import (
    ChannelMode,
    EnhancementOptions,
    ModelConstants as MC,
    Variant,
)
from solo1.dsp import (
    build_erb_filterbank,
    extract_chunk_features,
    master_audio,
    reconstruct_audio,
    resample_audio,
    vorbis_window,
)


def default_model_path(variant: Variant) -> Path:
    """Resolve the default ONNX weight path for the given Solo-1 variant."""
    filename = f"solo-1-{variant.value}.onnx"
    candidates = []
    env_dir = os.environ.get("SOLO1_WEIGHTS_DIR")
    if env_dir:
        candidates.append(Path(env_dir) / filename)
    candidates.extend([
        Path(__file__).resolve().parents[2] / "weights" / "onnx" / filename,
        Path.cwd() / "weights" / "onnx" / filename,
    ])
    for candidate in candidates:
        if candidate.is_file():
            return candidate
    raise FileNotFoundError(
        f"Solo-1 weight file '{filename}' not found. "
        "Pass model_path explicitly, set SOLO1_WEIGHTS_DIR, or run from the Model/ directory."
    )


@dataclass(frozen=True)
class EnhancementResult:
    """Output container returned by Solo-1 enhancement calls."""

    audio: np.ndarray  # [C, T] float32 at 48,000 Hz
    sample_rate: int
    variant: Variant
    measured_lufs: float
    measured_true_peak_dbfs: float
    model_predict_sec: float
    total_sec: float
    realtime_factor: float

    @property
    def channels(self) -> int:
        return int(self.audio.shape[0])

    @property
    def num_samples(self) -> int:
        return int(self.audio.shape[1])

    @property
    def duration_sec(self) -> float:
        return float(self.audio.shape[1]) / float(self.sample_rate)


class Solo1Enhancer:
    """Stateless 48 kHz speech enhancement engine powered by Solo-1."""

    def __init__(
        self,
        variant: Union[Variant, str] = Variant.DIRECT,
        model_path: Optional[Union[str, Path]] = None,
        providers: Optional[Sequence[str]] = None,
    ) -> None:
        self.variant = Variant(variant)
        self.model_path = Path(model_path) if model_path is not None else default_model_path(self.variant)
        if not self.model_path.is_file():
            raise FileNotFoundError(f"ONNX model file not found: {self.model_path}")

        sess_opts = ort.SessionOptions()
        sess_opts.graph_optimization_level = ort.GraphOptimizationLevel.ORT_ENABLE_ALL
        active_providers = list(providers) if providers is not None else ["CPUExecutionProvider"]
        self._session = ort.InferenceSession(str(self.model_path), sess_options=sess_opts, providers=active_providers)

        self._window = vorbis_window(MC.N_FFT)
        self._erb_fb = build_erb_filterbank(MC.SAMPLE_RATE, MC.N_FFT, MC.NB_ERB, MC.MIN_NB_ERB_FREQS)

    def _enhance_channel(self, mono_48k: np.ndarray) -> Tuple[np.ndarray, float]:
        """Run chunked stateless Solo-1 inference on a single 48 kHz mono channel."""
        spec, feat_erb, feat_spec, orig_len = extract_chunk_features(mono_48k, self._erb_fb, self._window)
        n_chunks = spec.shape[0]
        enhanced_chunks = np.empty_like(spec)

        t_pred_start = time.perf_counter()
        for i in range(n_chunks):
            out = self._session.run(
                ["spec_enhanced"],
                {
                    "spec": spec[i : i + 1],
                    "feat_erb": feat_erb[i : i + 1],
                    "feat_spec": feat_spec[i : i + 1],
                },
            )[0]
            enhanced_chunks[i] = out[0]
        t_pred = time.perf_counter() - t_pred_start

        reconstructed = reconstruct_audio(enhanced_chunks, self._window, orig_len)
        return reconstructed, t_pred

    def enhance_array(
        self,
        samples: np.ndarray,
        sample_rate: int = MC.SAMPLE_RATE,
        options: EnhancementOptions = EnhancementOptions(),
    ) -> EnhancementResult:
        """Enhance an in-memory audio array ([T] mono or [C, T] multi-channel)."""
        if sample_rate <= 0:
            raise ValueError(f"sample_rate must be positive, got {sample_rate}")
        t0 = time.perf_counter()
        arr = np.asarray(samples, dtype=np.float32)
        if arr.ndim == 1:
            arr = arr[None, :]
        elif arr.ndim != 2:
            raise ValueError(f"Expected 1D [T] or 2D [C, T] audio array, got shape {arr.shape}")
        if arr.shape[0] == 0:
            raise ValueError("Audio array must have at least 1 channel")

        if options.channel_mode == ChannelMode.MONO and arr.shape[0] > 1:
            arr = np.mean(arr, axis=0, keepdims=True, dtype=np.float32)

        audio_48k = resample_audio(arr, sample_rate, MC.SAMPLE_RATE)

        enhanced_channels = []
        predict_sec = 0.0
        for ch in range(audio_48k.shape[0]):
            enh_ch, dt = self._enhance_channel(audio_48k[ch])
            enhanced_channels.append(enh_ch)
            predict_sec += dt

        stacked = np.stack(enhanced_channels, axis=0)
        mastered, lufs, tp_dbfs = master_audio(stacked, MC.SAMPLE_RATE, options.mastering)

        total_sec = time.perf_counter() - t0
        audio_dur = mastered.shape[1] / float(MC.SAMPLE_RATE)
        rtf = audio_dur / max(total_sec, 1e-9)

        return EnhancementResult(
            audio=mastered,
            sample_rate=MC.SAMPLE_RATE,
            variant=self.variant,
            measured_lufs=lufs,
            measured_true_peak_dbfs=tp_dbfs,
            model_predict_sec=predict_sec,
            total_sec=total_sec,
            realtime_factor=rtf,
        )

    def enhance_file(
        self,
        input_path: Union[str, Path],
        output_path: Union[str, Path],
        options: EnhancementOptions = EnhancementOptions(),
        subtype: str = "PCM_24",
    ) -> EnhancementResult:
        """Read an audio file, enhance it with Solo-1, and write 48 kHz output."""
        data, sr = sf.read(str(input_path), dtype="float32", always_2d=True)
        # soundfile returns [T, C]; transpose to [C, T]
        result = self.enhance_array(data.T, sample_rate=sr, options=options)
        out_path = Path(output_path)
        out_path.parent.mkdir(parents=True, exist_ok=True)
        sf.write(str(out_path), result.audio.T, result.sample_rate, subtype=subtype)
        return result

    def enhance_bytes(
        self,
        audio_bytes: bytes,
        options: EnhancementOptions = EnhancementOptions(),
        output_format: str = "WAV",
        subtype: str = "PCM_24",
    ) -> Tuple[EnhancementResult, bytes]:
        """Enhance encoded audio bytes in memory and return (EnhancementResult, wav_bytes)."""
        with io.BytesIO(audio_bytes) as bio_in:
            data, sr = sf.read(bio_in, dtype="float32", always_2d=True)
        result = self.enhance_array(data.T, sample_rate=sr, options=options)
        with io.BytesIO() as bio_out:
            sf.write(bio_out, result.audio.T, result.sample_rate, format=output_format, subtype=subtype)
            return result, bio_out.getvalue()


def enhance_file(
    input_path: Union[str, Path],
    output_path: Union[str, Path],
    variant: Union[Variant, str] = Variant.DIRECT,
    options: EnhancementOptions = EnhancementOptions(),
) -> EnhancementResult:
    """Convenience one-shot wrapper to enhance a single audio file with Solo-1."""
    return Solo1Enhancer(variant=variant).enhance_file(input_path, output_path, options=options)


def enhance_array(
    samples: np.ndarray,
    sample_rate: int = MC.SAMPLE_RATE,
    variant: Union[Variant, str] = Variant.DIRECT,
    options: EnhancementOptions = EnhancementOptions(),
) -> EnhancementResult:
    """Convenience one-shot wrapper to enhance an in-memory NumPy audio array with Solo-1."""
    return Solo1Enhancer(variant=variant).enhance_array(samples, sample_rate=sample_rate, options=options)
