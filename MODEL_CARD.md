# Model Card: Solo-1

**Organization:** Asimov Super Intelligence  
**Model Name:** Solo-1 (`direct` and `organic` variants)  
**Version:** 1.0.0  
**Task:** Edge-Native Full-Band Speech Enhancement (Denoising, Dereverberation, Loudness Mastering)  
**Base Architecture:** DeepFilterNet 3 (Stateless TCN Adaptation)  
**Parameters:** 12,098,703 (float16 weights; 6-bit palettized in Core ML)  

## Architecture Summary

Solo-1 operates in the full-band complex STFT domain (`SAMPLE_RATE = 48000`, `N_FFT = 960`, `HOP_SIZE = 480`, Vorbis window) using a dual-branch topology:

1. **ERB Branch (`feat_erb`: `[B, 1, 200, 32]`)**: Predicts 32-band Equivalent Rectangular Bandwidth spectral gain masks applied to upper frequency bins (`96..480`).
2. **Deep Filtering Branch (`feat_spec`: `[B, 1, 200, 96, 2]`)**: Predicts 5-tap complex FIR filter coefficients across time for the lowest 96 frequency bins (`0..4.8 kHz`), preserving harmonic phase and vocal timbre.
3. **Stateless TCN Backbone**: Replaces recurrent GRUs with 1D depthwise-separable Temporal Convolutional Network (TCN) blocks over 200-frame (2.0 s) chunks with 2-frame lookahead, enabling zero-state execution on Apple Neural Engine, ONNX Runtime, TFLite, and `.soloker` kernels.

## Variants

| Variant | Character | Silence Floor | Best For |
| --- | --- | --- | --- |
| `solo-1-direct` | Clean, tight isolation | Near-zero | Solo voice, tutorials, narration, noisy rooms |
| `solo-1-organic` | Warm, breathable | Preserves room air | Treated rooms, interviews, multi-speaker takes |

## Intended Use & Limitations

- **Intended Use**: Enhancing human speech recorded on laptop mics, phone mics, Bluetooth headsets, or untreated rooms.
- **Out-of-Scope / Limitations**:
  - Treats non-speech audio (music, sound effects, ambient instruments) as noise and suppresses it.
  - Does not perform speaker separation (overlapping speakers remain mixed).
  - Does not clone, alter, or transcribe voices.

## Footprint & Runtime Characteristics

| Format | Precision | Disk Size | Target Runtime |
| --- | --- | --- | --- |
| ONNX (`.onnx`) | float16 weights, float32 I/O | 24.8 MB | CPU / GPU / Web via ONNX Runtime |
| `.soloker` | float16, 64-byte aligned | 24.2 MB | Native Solo-1 Kernel Format v1 (`SOLK`) |
| Core ML (`.mlmodelc`) | 6-bit palettized float16 | 9.1 MB | Apple Neural Engine (iOS 16+ / macOS 13+) |
| TFLite (`.tflite`) | float32 | 49.3 MB | Android / Edge via TFLite |

## License

- **Solo-1**: Apache License, Version 2.0 (`LICENSE`).
- **Upstream**: DeepFilterNet 3 (MIT License, `THIRD_PARTY_NOTICES.md`).
