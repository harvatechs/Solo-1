"""Vectorized DSP primitives, feature extraction, STFT/iSTFT, and ITU-R BS.1770 mastering for Solo-1 by Asimov Super Intelligence."""

from __future__ import annotations

import math
from functools import lru_cache
from typing import Tuple

import numpy as np
from scipy.signal import bilinear, lfilter, resample_poly

from solo1.config import MasteringConfig, ModelConstants as MC


def hz_to_erb(hz: float) -> float:
    """Convert frequency in Hz to Equivalent Rectangular Bandwidth (ERB) scale."""
    return 9.265 * math.log1p(hz / (24.7 * 9.265))


def erb_to_hz(erb: float) -> float:
    """Convert ERB scale value back to frequency in Hz."""
    return 24.7 * 9.265 * math.expm1(erb / 9.265)


@lru_cache(maxsize=4)
def vorbis_window(n: int = MC.N_FFT) -> np.ndarray:
    """Compute a perfect-reconstruction Vorbis analysis/synthesis window."""
    t = np.arange(n, dtype=np.float64)
    win = np.sin(0.5 * np.pi * np.sin(np.pi * (t + 0.5) / n) ** 2)
    return win.astype(np.float32)


@lru_cache(maxsize=4)
def build_erb_filterbank(
    sr: int = MC.SAMPLE_RATE,
    n_fft: int = MC.N_FFT,
    nb_erb: int = MC.NB_ERB,
    min_nb_freqs: int = MC.MIN_NB_ERB_FREQS,
) -> np.ndarray:
    """Construct the normalized ERB frequency-to-band projection matrix [F, NB_ERB]."""
    freq_bins = n_fft // 2 + 1
    erb_edges = np.linspace(hz_to_erb(0.0), hz_to_erb(sr / 2.0), nb_erb + 1)
    bin_width = sr / n_fft

    fb = np.zeros((freq_bins, nb_erb), dtype=np.float32)
    b_prev = 0
    for i in range(nb_erb):
        b_next = int(round(erb_to_hz(float(erb_edges[i + 1])) / bin_width))
        b_next = max(b_next, b_prev + min_nb_freqs)
        if i == nb_erb - 1:
            b_next = freq_bins
        b_next = min(b_next, freq_bins)
        width = max(1, b_next - b_prev)
        fb[b_prev:b_next, i] = 1.0 / width
        b_prev = b_next
    return fb


def resample_audio(audio: np.ndarray, orig_sr: int, target_sr: int = MC.SAMPLE_RATE) -> np.ndarray:
    """Resample 2D audio [C, T] cleanly using polyphase filtering."""
    if orig_sr == target_sr:
        return audio.astype(np.float32, copy=False)
    gcd = math.gcd(int(orig_sr), int(target_sr))
    up = int(target_sr) // gcd
    down = int(orig_sr) // gcd
    resampled = resample_poly(audio, up, down, axis=-1)
    return resampled.astype(np.float32, copy=False)


def extract_chunk_features(
    mono_signal: np.ndarray,
    erb_fb: np.ndarray,
    window: np.ndarray,
) -> Tuple[np.ndarray, np.ndarray, np.ndarray, int]:
    """Slice a 1D 48kHz signal into 200-frame chunks and compute Solo-1 input tensors.

    Returns:
        spec:      [N_chunks, 1, 200, 481, 2] float32
        feat_erb:  [N_chunks, 1, 200, 32]     float32
        feat_spec: [N_chunks, 1, 200, 96, 2]  float32
        orig_len:  int (original sample count before padding)
    """
    orig_len = len(mono_signal)
    chunk_samples = MC.CHUNK_FRAMES * MC.HOP_SIZE
    rem = orig_len % chunk_samples
    pad_samples = (chunk_samples - rem) if rem != 0 else 0
    if orig_len == 0:
        pad_samples = chunk_samples

    # Pad left by HOP_SIZE for unity-gain overlap-add at sample 0, and right for complete frames
    total_body = orig_len + pad_samples
    padded = np.pad(mono_signal.astype(np.float32, copy=False), (MC.HOP_SIZE, pad_samples + MC.N_FFT))
    n_chunks = total_body // chunk_samples
    n_frames = n_chunks * MC.CHUNK_FRAMES + 1

    frames = np.lib.stride_tricks.sliding_window_view(padded, MC.N_FFT)[:: MC.HOP_SIZE][:n_frames - 1]
    spec_c = np.fft.rfft(frames * window, axis=-1) / MC.N_FFT  # [T, 481]

    # Reshape into [N_chunks, 200, ...] for per-chunk normalization
    spec_c_chunks = spec_c.reshape(n_chunks, MC.CHUNK_FRAMES, MC.FREQ_BINS)

    # 1. ERB log-power with per-chunk zero-mean unit-variance normalization
    pow_spec = (spec_c_chunks.real ** 2 + spec_c_chunks.imag ** 2).astype(np.float32)
    erb = np.log10(np.maximum(pow_spec @ erb_fb, 1e-10))
    erb_mean = erb.mean(axis=1, keepdims=True)
    erb_std = erb.std(axis=1, keepdims=True) + 1e-8
    feat_erb = ((erb - erb_mean) / erb_std).astype(np.float32)[:, None, :, :]

    # 2. DF complex features normalized by per-chunk per-bin RMS
    df_c = spec_c_chunks[:, :, : MC.NB_DF]
    df_mag_sq = df_c.real ** 2 + df_c.imag ** 2 + 1e-8
    df_rms = np.sqrt(df_mag_sq.mean(axis=1, keepdims=True) + 1e-8)
    df_norm = df_c / df_rms
    feat_spec = np.stack([df_norm.real, df_norm.imag], axis=-1).astype(np.float32)[:, None, :, :, :]

    # 3. Full complex spectrogram
    spec = np.stack([spec_c_chunks.real, spec_c_chunks.imag], axis=-1).astype(np.float32)[:, None, :, :, :]
    return spec, feat_erb, feat_spec, orig_len


def reconstruct_audio(
    spec_enhanced: np.ndarray,
    window: np.ndarray,
    target_samples: int,
) -> np.ndarray:
    """Reconstruct time-domain 1D waveform from enhanced [N_chunks, 1, 200, 481, 2] STFT."""
    flat_spec = spec_enhanced[:, 0].reshape(-1, MC.FREQ_BINS, 2)
    n_frames = flat_spec.shape[0]
    complex_spec = flat_spec[..., 0] + 1j * flat_spec[..., 1]
    frames = (np.fft.irfft(complex_spec * MC.N_FFT, n=MC.N_FFT, axis=-1) * window).astype(np.float32)

    out_len = n_frames * MC.HOP_SIZE + MC.N_FFT
    output = np.zeros(out_len, dtype=np.float32)
    for i in range(n_frames):
        start = i * MC.HOP_SIZE
        output[start : start + MC.N_FFT] += frames[i]

    return output[MC.HOP_SIZE : MC.HOP_SIZE + target_samples]


@lru_cache(maxsize=4)
def _k_weighting_coeffs(sr: int = MC.SAMPLE_RATE) -> Tuple[Tuple[np.ndarray, np.ndarray], Tuple[np.ndarray, np.ndarray]]:
    """Compute ITU-R BS.1770-4 K-weighting pre-filter and RLB high-pass coefficients."""
    # Stage 1: High-shelf pre-filter (+4 dB above ~1.68 kHz)
    f0_shelf = 1681.974450955533
    g_db = 3.999843853973347
    q_shelf = 0.7071752369554196
    vh = 10.0 ** (g_db / 20.0)
    vb = vh ** 0.4996667741545416
    k = math.tan(math.pi * f0_shelf / sr)
    a0 = 1.0 + k / q_shelf + k * k
    b1 = np.array([
        (vh + vb * k / q_shelf + k * k) / a0,
        2.0 * (k * k - vh) / a0,
        (vh - vb * k / q_shelf + k * k) / a0,
    ])
    a1 = np.array([1.0, 2.0 * (k * k - 1.0) / a0, (1.0 - k / q_shelf + k * k) / a0])

    # Stage 2: RLB high-pass filter (~38 Hz)
    f0_hp = 38.13547087602444
    q_hp = 0.5003270373238773
    b_hp_s = [1.0, 0.0, 0.0]
    a_hp_s = [1.0, 2.0 * math.pi * f0_hp / q_hp, (2.0 * math.pi * f0_hp) ** 2]
    b2, a2 = bilinear(b_hp_s, a_hp_s, fs=sr)
    return (b1, a1), (b2, a2)


def measure_lufs(audio: np.ndarray, sr: int = MC.SAMPLE_RATE) -> float:
    """Measure ITU-R BS.1770-4 integrated loudness in LUFS for [C, T] audio."""
    if audio.size == 0:
        return -70.0
    (b1, a1), (b2, a2) = _k_weighting_coeffs(sr)
    kw = lfilter(b2, a2, lfilter(b1, a1, audio.astype(np.float64), axis=-1), axis=-1)

    block_len = int(0.4 * sr)
    step = int(0.1 * sr)
    n_samples = kw.shape[-1]

    if n_samples < block_len:
        power = float(np.sum(np.mean(kw ** 2, axis=-1)))
        return -0.691 + 10.0 * math.log10(max(power, 1e-12))

    # Overlapping 400ms blocks with 75% overlap (100ms step)
    starts = range(0, n_samples - block_len + 1, step)
    block_powers = np.array(
        [float(np.sum(np.mean(kw[:, s : s + block_len] ** 2, axis=-1))) for s in starts],
        dtype=np.float64,
    )
    block_lufs = -0.691 + 10.0 * np.log10(np.maximum(block_powers, 1e-12))

    # Absolute gate (-70 LUFS)
    abs_mask = block_lufs > -70.0
    if not np.any(abs_mask):
        return -70.0
    gamma_a = -0.691 + 10.0 * math.log10(max(float(np.mean(block_powers[abs_mask])), 1e-12))

    # Relative gate (gamma_a - 10 LU)
    rel_mask = block_lufs > (gamma_a - 10.0)
    if not np.any(rel_mask):
        return float(gamma_a)
    return float(-0.691 + 10.0 * math.log10(max(float(np.mean(block_powers[rel_mask])), 1e-12)))


def measure_true_peak_dbfs(audio: np.ndarray) -> float:
    """Estimate true-peak level in dBFS using 4x oversampling."""
    if audio.size == 0:
        return -120.0
    oversampled = resample_poly(audio.astype(np.float64), 4, 1, axis=-1)
    peak = float(np.max(np.abs(oversampled)))
    return 20.0 * math.log10(max(peak, 1e-12))


def master_audio(
    audio: np.ndarray,
    sr: int,
    config: MasteringConfig,
) -> Tuple[np.ndarray, float, float]:
    """Apply joint-channel LUFS normalization and true-peak ceiling limiting to [C, T] audio.

    Returns:
        mastered: [C, T] float32
        measured_lufs: float
        measured_true_peak_dbfs: float
    """
    work = audio.astype(np.float32, copy=True)
    if work.ndim == 1:
        work = work[None, :]

    # Optional per-channel loudness balancing before joint mastering
    if config.balance_channels_lufs and work.shape[0] > 1 and config.target_lufs is not None:
        ch_lufs = [measure_lufs(work[c : c + 1], sr) for c in range(work.shape[0])]
        active_lufs = [l for l in ch_lufs if l > -65.0]
        if active_lufs:
            mean_lufs = float(np.mean(active_lufs))
            for c in range(work.shape[0]):
                if ch_lufs[c] > -65.0:
                    delta_db = float(np.clip(mean_lufs - ch_lufs[c], -12.0, 12.0))
                    work[c] *= float(10.0 ** (delta_db / 20.0))

    # Joint gain across all channels preserves stereo image
    if config.target_lufs is not None:
        current_lufs = measure_lufs(work, sr)
        if current_lufs > -65.0:
            gain_db = float(np.clip(config.target_lufs - current_lufs, -config.max_gain_db, config.max_gain_db))
            work *= float(10.0 ** (gain_db / 20.0))

    # Joint 4x true-peak ceiling limiter with smooth soft-knee envelope
    ceiling_lin = float(10.0 ** (config.true_peak_ceiling_dbfs / 20.0))
    tp_db = measure_true_peak_dbfs(work)
    if tp_db > config.true_peak_ceiling_dbfs:
        # Smooth joint-envelope gain reduction across channels, then 4x true-peak ceiling trim
        env = np.max(np.abs(work), axis=0)
        soft_gain = np.where(env > ceiling_lin, ceiling_lin / np.maximum(env, 1e-12), 1.0).astype(np.float32)
        work *= soft_gain[None, :]
        tp_after = measure_true_peak_dbfs(work)
        if tp_after > config.true_peak_ceiling_dbfs:
            work *= float(10.0 ** ((config.true_peak_ceiling_dbfs - tp_after) / 20.0))

    final_lufs = measure_lufs(work, sr)
    final_tp = measure_true_peak_dbfs(work)
    return work, final_lufs, final_tp
