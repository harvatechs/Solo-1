# Solo-1 Model Narratives

**Asimov Super Intelligence**  

---

## 1. The Acoustic Problem

Real-world speech rarely happens in a treated vocal booth. Creators record in spare bedrooms, engineers join calls from coffee shops, and journalists capture voice notes on phone microphones. The resulting signal suffers from three distinct degradations:

1. **Additive Stationary & Non-Stationary Noise**: HVAC hum, laptop fans, keyboard clicks, traffic rumble.
2. **Convolutive Room Reverberation**: Late reflections off drywall and desks that smear consonants and push the voice into the background.
3. **Inconsistent Loudness & Dynamics**: Unmastered recordings sit anywhere from -32 LUFS to -9 LUFS with uncontrolled transient peaks.

Solo-1 solves all three in a single deterministic local pipeline, without cloud latency, per-minute API fees, or sending private audio off-device.

---

## 2. Architectural Story: From Recurrent GRUs to Stateless TCNs

Upstream DeepFilterNet 3 uses Gated Recurrent Units (GRUs) to model temporal context across frames. While effective on CPUs, recurrent state creates friction on modern edge accelerators (Apple Neural Engine, mobile NPUs, WebAssembly SIMD): every frame depends sequentially on the hidden state of the previous frame.

Solo-1's graph replaces the recurrent GRU backbone with **1D Depthwise-Separable Temporal Convolutional Network (TCN) blocks** (retained under the internal weight prefix `enc.emb_gru.gru.tcns.*.blocks.*` for checkpoint compatibility) operating over fixed **200-frame (2.0-second)** windows with a **2-frame (20 ms) lookahead**.

This design yields three concrete engineering wins:
- **Zero-State Determinism**: Every 2.0-second chunk is completely independent and parallelizable across NPU/ANE execution units.
- **Dual-Domain Precision**:
  - **0–4.8 kHz (96 DF bins)**: Enhanced via a learned **5-tap complex Deep Filter** that reconstructs harmonic phase and suppresses inter-harmonic noise without metallic artifacts.
  - **4.8–24 kHz (385 bins)**: Enhanced via a smooth **32-band ERB gain mask** that preserves crisp sibilants (`S`, `T`, `F`) without harshness.
- **Compact Footprint**: 12,098,703 parameters fit into ~24.8 MB (fp16 ONNX), ~24.2 MB (`.soloker` v1), or ~9.1 MB (6-bit palettized Core ML).

---

## 3. Two Voices: `direct` vs. `organic`

Both variants share the exact same 1,908-node graph topology, latency, and compute cost. They differ purely in their fine-tuned weights:

- **`solo-1-direct` (Default)**: Aggressive noise-floor gating and dereverberation. Silences drop near true zero, delivering an intimate, close-miked sound even from a noisy laptop mic.
- **`solo-1-organic`**: Preserves subtle room air, natural breaths, and vocal texture. Built for treated rooms, interviews, and multi-guest conversations where digital dead-air between sentences sounds unnatural.

---

## 4. Joint Stereo Mastering

Most speech enhancers collapse stereo recordings to mono. Solo-1 defaults to mono for speed, but when `ChannelMode.PRESERVE` is enabled, it enhances left and right channels independently and then masters them **jointly**, computing a single ITU-R BS.1770-4 integrated loudness gain (`INTIMATE -16`, `PRESENCE -14`, or `CINEMA -23` LUFS) and a shared 4x true-peak limiter envelope across both channels. The stereo image stays locked exactly as recorded.
