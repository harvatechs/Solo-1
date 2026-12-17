<div align="center">

<img src="assets/solo-logo.png" alt="Solo-1 Logo" width="110" />

# Solo-1

**Edge-Native Full-Band Speech Enhancement**  
*By **Asimov Super Intelligence***

[![License: Apache-2.0](https://img.shields.io/badge/License-Apache--2.0-blue.svg)](LICENSE)
[![Python 3.9+](https://img.shields.io/badge/Python-3.9%2B-3776AB.svg)](pyproject.toml)
[![Full-Band Audio](https://img.shields.io/badge/Audio-Full--Band%20HD-0f766e.svg)](docs/DEVELOPER_GUIDE.md)
[![Parameters: 12.1M](https://img.shields.io/badge/Parameters-12.1M-6d28d9.svg)](MODEL_CARD.md)

*Every voice deserves to be heard with effortless clarity. Solo-1 strips away the world's distractions right where you create, leaving only pure, intimate presence.*

<br />

<img src="assets/solo-banner.gif" alt="Solo-1 by Asimov Super Intelligence" width="100%" />

</div>

---

## Why Solo-1

Great ideas happen in coffee shops, spare bedrooms, and airport lounges, not soundproofed booths. Until now, making a raw recording sound unforgettable meant either fighting complex audio chains or shipping private speech to distant cloud servers.

**Solo-1** changes that. Built by **Asimov Super Intelligence**, it brings full-spectrum speech isolation, room dereverberation, and master-grade loudness mastering into a single, zero-cloud, edge-native engine. One command, one SDK, across **Python, iOS/macOS (Core ML), Android (TFLite), Web (WASM/WebGPU), C++, Rust, Go, C#, and `.soloker` native kernels**.

## Architecture

```mermaid
flowchart TD
    classDef io fill:#0f172a,stroke:#334155,color:#f8fafc,stroke-width:1.5px
    classDef dsp fill:#1e293b,stroke:#0f766e,color:#e2e8f0,stroke-width:1.5px
    classDef core fill:#312e81,stroke:#6366f1,color:#eef2ff,stroke-width:1.5px
    classDef master fill:#064e3b,stroke:#10b981,color:#ecfdf5,stroke-width:1.5px

    IN(["Raw Audio Input<br/>Mono or Stereo · Any Sample Rate"]):::io

    subgraph S1["1 · Signal Conditioning & Analysis"]
        RS["Polyphase Resampler<br/>Full-Band HD"]:::dsp
        STFT["Vorbis STFT<br/>N=960 · Hop=480 · 481 bins"]:::dsp
        RS --> STFT
    end

    subgraph S2["2 · Dual-Branch Stateless TCN (200-Frame · 2.0s Chunks)"]
        ERB["ERB Branch<br/>32 log-power bands (4.8–24 kHz)"]:::core
        DF["Deep Filtering Branch<br/>96 complex bins (0–4.8 kHz)"]:::core
        TCN["Stateless 1D Depthwise TCN Backbone<br/>12.1M Params · 2-Frame Lookahead"]:::core
        MASK["ERB Spectral Gain Mask<br/>Bins 96..480"]:::core
        FIR["5-Tap Complex FIR Filter<br/>Bins 0..95"]:::core

        ERB --> TCN
        DF --> TCN
        TCN --> MASK
        TCN --> FIR
    end

    subgraph S3["3 · Reconstruction & Joint Mastering"]
        ISTFT["Vorbis iSTFT & Overlap-Add<br/>Phase + Magnitude Synthesis"]:::dsp
        LUFS["ITU-R BS.1770-4 Mastering<br/>INTIMATE (-16) · PRESENCE (-14) · CINEMA (-23)"]:::master
        TP["4x-Oversampled True-Peak Limiter<br/>-1.0 dBFS Ceiling · Joint Stereo Envelope"]:::master
        ISTFT --> LUFS --> TP
    end

    OUT(["Mastered Full-Band HD WAV"]):::io

    IN --> RS
    STFT --> ERB
    STFT --> DF
    MASK --> ISTFT
    FIR --> ISTFT
    TP --> OUT
```

---

## Two Voices. Zero Compromise.

- **`solo-1-direct`** *(default)*: Pure vocal isolation. Background hum, keyboard clicks, fans, and harsh room echo fall away completely.
- **`solo-1-organic`**: Preserves organic room air, breath, and human warmth, ideal when the space is part of the story.
- **Stateless TCN Architecture**: Replaces sequential recurrent states with 1D depthwise-separable TCN blocks over 200-frame windows, making it deterministic, parallelizable, and NPU/ANE-ready.
- **Mastering Profiles Built In**: Integrated ITU-R BS.1770-4 K-weighted loudness targeting (`INTIMATE -16`, `PRESENCE -14`, `CINEMA -23` LUFS) with a 4x-oversampled true-peak ceiling limiter (`-1.0 dBFS`).
- **Joint Stereo Preservation**: Optional `ChannelMode.PRESERVE` processes both channels and masters them with a shared gain and limiter envelope so stereo imaging stays locked.

---

## Quickstart (Python)

### Install

```bash
git clone https://github.com/harvatechs/Solo-1.git
cd Solo-1
pip install -e .
```

### Python SDK

```python
from solo1 import Solo1Enhancer, EnhancementOptions, MasteringProfile, MasteringConfig, ChannelMode

enhancer = Solo1Enhancer(variant="direct")

# Enhance a file with Intimate (-16 LUFS) mastering
result = enhancer.enhance_file("raw_voice.wav", "solo1_master.wav")
print(f"RTF: {result.realtime_factor:.1f}x | LUFS: {result.measured_lufs:.2f} | TP: {result.measured_true_peak_dbfs:.2f} dBFS")

# Stereo preservation + Presence (-14 LUFS) profile
stereo_opts = EnhancementOptions(
    channel_mode=ChannelMode.PRESERVE,
    mastering=MasteringConfig.from_profile(MasteringProfile.PRESENCE, balance_channels_lufs=True),
)
stereo_result = enhancer.enhance_file("stereo_in.wav", "stereo_out.wav", options=stereo_opts)
```

### CLI

```bash
solo1-enhance raw_voice.wav solo1_master.wav --variant direct --profile intimate
```

---

## Build Anywhere: Multi-Language & Hardware Guides

Ready-to-use integration code for mobile apps, web apps, desktop software, backend services, and embedded hardware is available in **[docs/INTEGRATIONS.md](docs/INTEGRATIONS.md)**:

- **Mobile**: Swift (iOS/macOS Core ML + Apple Neural Engine) · Kotlin (Android TFLite + XNNPACK/NNAPI)
- **Web & Node**: JavaScript / TypeScript (`onnxruntime-web` WASM/WebGPU & `onnxruntime-node`)
- **Systems & Desktop**: C / C++ (`onnxruntime_cxx_api`) · Rust (`ort`) · Go (`onnxruntime_go`) · C# / .NET / Unity (`Microsoft.ML.OnnxRuntime`)
- **Hardware & Edge DSP**: `.soloker` v1 native fp16 kernel format, Apple ANE, Android NPU, ARM64 Linux / Raspberry Pi, Jetson, and 200-frame streaming ring-buffer design

---

## White-Label Reference Applications

Solo-1 ships with ready-to-customize, white-label reference applications so teams can launch immediately on web and mobile:

- **White-Label Web App** ([`web-app/`](web-app/)): Full-stack web application (`frontend/`, `backend/`, and [`start.ps1`](web-app/start.ps1)) powered by Solo-1 for browser-based upload, enhancement, and playback.
- **White-Label Android App** ([`android-app/`](android-app/)): Native Kotlin Gradle Android application ([`build.gradle.kts`](android-app/build.gradle.kts)) integrating Solo-1 (`weights/tflite/`) for edge-native mobile speech enhancement.

---

## Repository Layout

| Path | Description |
| --- | --- |
| `assets/` | Brand logo (`solo-logo.png`) and animated banner (`solo-banner.gif`) |
| `src/solo1/` | Vectorized Python SDK, `.soloker` reader, and CLI (`config.py`, `dsp.py`, `engine.py`, `soloker.py`, `cli.py`) |
| `web-app/` | White-label full-stack web application (`frontend/`, `backend/`, `start.ps1`) |
| `android-app/` | White-label native Kotlin Android application (`app/`, `build.gradle.kts`) |
| `weights/onnx/` | `solo-1-direct.onnx` & `solo-1-organic.onnx` (ONNX opset 17, fp16 weights) |
| `weights/soloker/` | `solo-1-direct.soloker` & `solo-1-organic.soloker` (Solo-1 Kernel Format v1, 64-byte aligned fp16) |
| `weights/coreml/` | `solo-1-direct.mlmodelc` (+ `.mlmodelc.zip`) & `solo-1-organic.mlmodelc` (+ `.mlmodelc.zip`) |
| `weights/tflite/` | `solo-1-direct.tflite` & `solo-1-organic.tflite` (`TFL3` FlatBuffer) |
| `notebooks/` | `Solo_1_Quickstart.ipynb`: interactive Google Colab notebook |
| `docs/` | `INTEGRATIONS.md`, `DEVELOPER_GUIDE.md`, `MODEL_NARRATIVES.md`, `BYTE_LEVEL_ANALYSIS.md` |
| `tests/` | `test_solo1.py`: metadata, `.soloker`, DSP, mastering, and CLI test suite |

---

## Documentation & Community

- [Multi-Language & Hardware Integrations](docs/INTEGRATIONS.md): Swift, Kotlin, JS/TS, C++, Rust, Go, C#, and Edge DSP
- [Developer Guide](docs/DEVELOPER_GUIDE.md): Full Python SDK, CLI, and STFT/iSTFT tensor contract
- [Model Narratives](docs/MODEL_NARRATIVES.md): Architectural design, stateless TCNs, and acoustic profiles
- [Byte-Level Binary Specification](docs/BYTE_LEVEL_ANALYSIS.md): Binary format, tensor schema, and metadata specification
- [Model Card](MODEL_CARD.md): Specifications, intended use, and limitations
- [Contributing Guide](CONTRIBUTING.md) · [Code of Conduct](CODE_OF_CONDUCT.md) · [Security Policy](SECURITY.md)

---

## License & Attribution

- **Solo-1** is open-sourced by **Asimov Super Intelligence** under the **[Apache License, Version 2.0](LICENSE)**.
- Upstream architecture attribution: **DeepFilterNet 3** (MIT License). See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
