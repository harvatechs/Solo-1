# Solo-1 Developer Guide

**Product:** Solo-1 Edge-Native Speech Enhancement  
**Vendor:** Asimov Super Intelligence  
**Version:** 1.0.0  

---

## 1. Installation

```bash
git clone https://github.com/harvatechs/Solo-1.git
cd Solo-1
pip install -e ".[dev]"
```

Requirements: Python >= 3.9, `numpy`, `scipy`, `onnxruntime`, `soundfile`.  
If running outside `Model/`, set `SOLO1_WEIGHTS_DIR=/path/to/weights/onnx` or pass `model_path` to `Solo1Enhancer`.

---

## 2. Python SDK Reference

### `Solo1Enhancer(variant="direct", model_path=None, providers=None)`

- `variant`: `Variant.DIRECT` (`"direct"`, default) or `Variant.ORGANIC` (`"organic"`).
- `model_path`: Optional explicit path to a `.onnx` weight file.
- `providers`: Optional ONNX Runtime execution providers (defaults to `["CPUExecutionProvider"]`).
- Methods: `enhance_array(samples, sample_rate=48000, options=...)`, `enhance_file(input_path, output_path, options=..., subtype="PCM_24")`, and `enhance_bytes(audio_bytes, options=..., output_format="WAV", subtype="PCM_24")`.

### Convenience Helpers

- `enhance_file(input_path, output_path, variant="direct", options=...)`: One-shot file enhancement.
- `enhance_array(samples, sample_rate=48000, variant="direct", options=...)`: One-shot array enhancement.
- `default_model_path(variant)`: Resolves the `.onnx` weight path via `SOLO1_WEIGHTS_DIR`, package root, or current working directory.
- `inspect_soloker(path)`: Parses and validates a `.soloker` v1 binary kernel file (`SOLK`).

### `EnhancementOptions(channel_mode=ChannelMode.MONO, mastering=MasteringConfig())`

- `channel_mode`: `ChannelMode.MONO` (downmixes multi-channel input to mono) or `ChannelMode.PRESERVE` (enhances each channel and applies joint stereo mastering).
- `mastering`: `MasteringConfig(target_lufs=-16.0, true_peak_ceiling_dbfs=-1.0, balance_channels_lufs=False, max_gain_db=24.0)`.

### `EnhancementResult`

Returned by `enhance_array`, `enhance_file`, and `enhance_bytes`:
- `audio` (`np.ndarray`, `[C, T]` `float32` full-band HD)
- `sample_rate` (`int`, `48000`)
- `variant` (`Variant`)
- `measured_lufs` (`float`, ITU-R BS.1770-4 integrated loudness)
- `measured_true_peak_dbfs` (`float`, 4x-oversampled true peak)
- `model_predict_sec`, `total_sec`, `realtime_factor`, `channels`, `num_samples`, `duration_sec`

### Examples

```python
import numpy as np
from solo1 import Solo1Enhancer, EnhancementOptions, ChannelMode, MasteringProfile, MasteringConfig

enhancer = Solo1Enhancer(variant="direct")
result = enhancer.enhance_file("input.wav", "output.wav")

# Stereo preservation + Presence (-14 LUFS) profile
samples = np.zeros((2, 48_000 * 2), dtype=np.float32)
opts = EnhancementOptions(
    channel_mode=ChannelMode.PRESERVE,
    mastering=MasteringConfig.from_profile(MasteringProfile.PRESENCE, balance_channels_lufs=True),
)
res = enhancer.enhance_array(samples, sample_rate=48_000, options=opts)
```

### Mastering Profiles

| Profile | Target Loudness | Default True-Peak Ceiling |
| --- | --- | --- |
| `MasteringProfile.INTIMATE` | -16.0 LUFS | -1.0 dBFS |
| `MasteringProfile.PRESENCE` | -14.0 LUFS | -1.0 dBFS |
| `MasteringProfile.CINEMA` | -23.0 LUFS | -1.0 dBFS |

---

## 3. CLI Reference

```bash
solo1-enhance <input> <output> [--variant direct|organic] [--profile intimate|presence|cinema|raw] [--stereo] [--balance-channels] [--model-path PATH]
```

| Flag | Default | Description |
| --- | --- | --- |
| `--variant` | `direct` | Acoustic profile (`direct` or `organic`) |
| `--profile` | `intimate` | Loudness profile (`intimate`, `presence`, `cinema`, `raw`) |
| `--stereo` | `False` | Preserve stereo channels instead of downmixing to mono |
| `--balance-channels` | `False` | Balance active channel loudness before joint mastering |
| `--model-path` | `None` | Explicit path to a `.onnx` weight file |

---

## 4. DSP & Tensor Contract (Multi-Runtime Integration)

| Parameter | Value |
| --- | --- |
| Internal Sample Rate | 48,000 Hz (Full-Band HD) |
| FFT Size (`N_FFT`) | 960 (20 ms) |
| Hop Size (`HOP_SIZE`) | 480 (10 ms) |
| Window | Vorbis: $\sin(\frac{\pi}{2}\sin^2(\frac{\pi(n+0.5)}{N}))$ |
| Frequency Bins | 481 (`N_FFT // 2 + 1`) |
| ERB Bands (`NB_ERB`) | 32 (`min_nb_freqs = 2`, 0–24 kHz) |
| DF Bins (`NB_DF`) | 96 (0–4.8 kHz) |
| Chunk Length | 200 frames (2.0 s = 96,000 samples) |

### Analysis & Synthesis Reconstruction Contract

1. **Left-Padding**: Prepend `HOP_SIZE` (480) zeros before framing so sample 0 receives full unity-gain overlap-add coverage (`vorbis_window^2` sums to `1.0`).
2. **Forward STFT**: Compute `rfft(frame * window) / N_FFT` per 960-sample frame.
3. **Inverse STFT & Overlap-Add**: For each enhanced frame in `spec_enhanced`, compute `irfft(complex_spec * N_FFT, n=960) * window`, overlap-add at `frame_idx * HOP_SIZE`, and slice `[HOP_SIZE : HOP_SIZE + original_samples]`.

### Tensor Shapes

- **ONNX / TFLite (`float32`, `batch = 1`)**:
  - `spec`: `[1, 1, 200, 481, 2]`, `feat_erb`: `[1, 1, 200, 32]`, `feat_spec`: `[1, 1, 200, 96, 2]` -> `spec_enhanced`: `[1, 1, 200, 481, 2]`.
- **Core ML (`float16`, `batch = 4`, NCHW layout)**:
  - `spec`: `[4, 2, 481, 200]`, `feat_erb`: `[4, 1, 32, 200]`, `feat_spec`: `[4, 2, 96, 200]` -> `spec_enhanced`: `[4, 2, 481, 200]`.
  - Compiled with static `batch = 4` (8 seconds per ANE dispatch) to maximize Apple Neural Engine throughput; pad unused batch slots with zeros for clips shorter than 8 seconds.

---

## 5. Multi-Language & Hardware Integrations

For copy-pasteable production examples in **Swift (iOS/macOS Core ML)**, **Kotlin (Android TFLite)**, **JavaScript/TypeScript (Web & Node)**, **C/C++**, **Rust**, **Go**, **C#/.NET**, and **Embedded/Edge DSP**, see [INTEGRATIONS.md](INTEGRATIONS.md).

---

## 6. Verification

```bash
pytest tests/test_solo1.py -v
```
