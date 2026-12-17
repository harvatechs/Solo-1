"""End-to-end metadata, .soloker, DSP, mastering, and CLI verification tests for Solo-1 by Asimov Super Intelligence."""

from __future__ import annotations

import json
import sys
import zipfile
from pathlib import Path

import numpy as np
import onnx
import pytest

MODEL_ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(MODEL_ROOT / "src"))

from solo1 import (
    ChannelMode,
    EnhancementOptions,
    MasteringConfig,
    MasteringProfile,
    Solo1Enhancer,
    Variant,
    enhance_array,
    inspect_soloker,
)
from solo1.cli import main as cli_main


def _make_noisy_speech(sr: int = 48_000, duration: float = 2.0, seed: int = 42):
    t = np.linspace(0.0, duration, int(sr * duration), endpoint=False, dtype=np.float32)
    clean = (
        0.25 * np.sin(2.0 * np.pi * 180.0 * t)
        + 0.15 * np.sin(2.0 * np.pi * 360.0 * t)
        + 0.10 * np.sin(2.0 * np.pi * 540.0 * t)
    ) * (0.5 + 0.5 * np.sin(2.0 * np.pi * 3.0 * t))
    noise = 0.08 * np.random.RandomState(seed).randn(len(t)).astype(np.float32)
    return clean.astype(np.float32), (clean + noise).astype(np.float32)


@pytest.mark.parametrize("variant", ["direct", "organic"])
def test_solo1_metadata_all_formats(variant: str):
    """Verify Solo-1 / Asimov Super Intelligence metadata across ONNX, .soloker, TFLite, and CoreML."""
    # ONNX
    m = onnx.load(str(MODEL_ROOT / "weights" / "onnx" / f"solo-1-{variant}.onnx"), load_external_data=False)
    assert m.producer_name == "Asimov Super Intelligence"
    assert m.producer_version == "1.0.0"
    assert m.domain == "ai.asimov.solo1"
    assert m.model_version == 1
    assert m.graph.name == f"solo1_{variant}"
    props = {p.key: p.value for p in m.metadata_props}
    expected_props = {
        "model_name": "Solo-1",
        "variant": variant,
        "vendor": "Asimov Super Intelligence",
        "version": "1.0.0",
        "sample_rate": "48000",
        "n_fft": "960",
        "hop_size": "480",
        "nb_erb": "32",
        "nb_df": "96",
        "chunk_frames": "200",
        "base_architecture": "DeepFilterNet3-TCN-Stateless",
    }
    assert props == expected_props

    # .soloker v1
    hdr = inspect_soloker(MODEL_ROOT / "weights" / "soloker" / f"solo-1-{variant}.soloker")
    assert hdr.magic == b"SOLK"
    assert hdr.version == 1
    assert hdr.alignment == 64
    assert hdr.num_tensors == 268
    assert len(hdr.tensors) == 268

    # TFLite
    tfl_bytes = (MODEL_ROOT / "weights" / "tflite" / f"solo-1-{variant}.tflite").read_bytes()
    assert tfl_bytes[4:8] == b"TFL3"
    assert f"solo1-{variant}".encode("ascii") in tfl_bytes

    # CoreML metadata.json + binary metadata + zip
    ml_dir = MODEL_ROOT / "weights" / "coreml" / f"solo-1-{variant}.mlmodelc"
    ml_meta = json.loads((ml_dir / "metadata.json").read_text(encoding="utf-8"))
    assert ml_meta[0]["generatedClassName"] == f"solo1_{variant}_ane_b4_palette6"
    assert ml_meta[0]["userDefinedMetadata"]["ai.asimov.model"] == "Solo-1"
    assert ml_meta[0]["userDefinedMetadata"]["ai.asimov.vendor"] == "Asimov Super Intelligence"
    assert ml_meta[0]["userDefinedMetadata"]["ai.asimov.variant"] == variant
    assert ml_meta[0]["userDefinedMetadata"]["ai.asimov.version"] == "1.0.0"

    coremldata = (ml_dir / "coremldata.bin").read_bytes()
    analytics_bin = (ml_dir / "analytics" / "coremldata.bin").read_bytes()
    assert b"spec_enhanced" in coremldata
    assert b"NeuralNetworkModelDetails" in analytics_bin

    zip_path = MODEL_ROOT / "weights" / "coreml" / f"solo-1-{variant}.mlmodelc.zip"
    with zipfile.ZipFile(zip_path, "r") as zf:
        names = zf.namelist()
        assert len(names) == 5
        assert all(not Path(n).name.startswith("._") for n in names)
        assert any(n.endswith("weights/weight.bin") for n in names)


@pytest.mark.parametrize("variant", [Variant.DIRECT, Variant.ORGANIC])
def test_enhancement_improves_snr_and_masters_lufs(variant: Variant):
    clean, noisy = _make_noisy_speech()
    opts = EnhancementOptions(
        channel_mode=ChannelMode.MONO,
        mastering=MasteringConfig.from_profile(MasteringProfile.INTIMATE, true_peak_ceiling_dbfs=-1.0),
    )
    res = enhance_array(noisy, sample_rate=48_000, variant=variant, options=opts)
    assert res.sample_rate == 48_000
    assert res.channels == 1
    assert res.num_samples == len(noisy)
    assert res.measured_true_peak_dbfs <= -0.95
    assert -18.5 <= res.measured_lufs <= -14.0

    enh = res.audio[0]
    scale = float(np.dot(enh, clean) / max(np.dot(enh, enh), 1e-12))
    enh_scaled = enh * scale
    in_snr = 10.0 * np.log10(np.mean(clean ** 2) / np.mean((noisy - clean) ** 2))
    out_snr = 10.0 * np.log10(np.mean(clean ** 2) / max(np.mean((enh_scaled - clean) ** 2), 1e-12))
    assert out_snr > in_snr + 3.0


def test_stereo_preserve_and_resampling_and_file_io(tmp_path: Path):
    _, noisy = _make_noisy_speech(sr=16_000, duration=1.5)
    stereo_16k = np.stack([noisy, noisy * 0.5], axis=0)
    enhancer = Solo1Enhancer(variant=Variant.DIRECT)

    opts = EnhancementOptions(
        channel_mode=ChannelMode.PRESERVE,
        mastering=MasteringConfig.from_profile(MasteringProfile.PRESENCE, balance_channels_lufs=True),
    )
    res = enhancer.enhance_array(stereo_16k, sample_rate=16_000, options=opts)
    assert res.sample_rate == 48_000
    assert res.channels == 2
    assert res.num_samples == int(1.5 * 48_000)

    in_wav = tmp_path / "in.wav"
    out_wav = tmp_path / "out.wav"
    import soundfile as sf

    sf.write(str(in_wav), stereo_16k.T, 16_000)
    rc = cli_main([str(in_wav), str(out_wav), "--variant", "organic", "--profile", "intimate", "--stereo"])
    assert rc == 0
    assert out_wav.is_file()
    out_data, out_sr = sf.read(str(out_wav), always_2d=True)
    assert out_sr == 48_000
    assert out_data.shape[1] == 2


def test_input_validation_and_silent_stereo_balance():
    enhancer = Solo1Enhancer(variant=Variant.DIRECT)
    with pytest.raises(ValueError, match="sample_rate"):
        enhancer.enhance_array(np.zeros(4800, dtype=np.float32), sample_rate=0)
    with pytest.raises(ValueError, match="channel"):
        enhancer.enhance_array(np.zeros((0, 4800), dtype=np.float32), sample_rate=48_000)

    _, noisy = _make_noisy_speech(sr=48_000, duration=1.0)
    stereo_one_silent = np.stack([noisy, np.zeros_like(noisy)], axis=0)
    opts = EnhancementOptions(
        channel_mode=ChannelMode.PRESERVE,
        mastering=MasteringConfig.from_profile(
            MasteringProfile.INTIMATE, true_peak_ceiling_dbfs=-1.0, balance_channels_lufs=True
        ),
    )
    res = enhancer.enhance_array(stereo_one_silent, sample_rate=48_000, options=opts)
    assert res.measured_true_peak_dbfs <= -0.99
    assert -18.5 <= res.measured_lufs <= -14.0
