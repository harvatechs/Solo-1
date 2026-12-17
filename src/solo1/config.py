"""Configuration types, acoustic constants, and mastering profiles for Solo-1 by Asimov Super Intelligence."""

from __future__ import annotations

from dataclasses import dataclass
from enum import Enum
from typing import Optional


class ModelConstants:
    """Immutable DSP and tensor geometry constants for Solo-1 full-band audio."""

    SAMPLE_RATE: int = 48_000
    N_FFT: int = 960
    HOP_SIZE: int = 480
    FREQ_BINS: int = N_FFT // 2 + 1  # 481
    NB_ERB: int = 32
    NB_DF: int = 96
    MIN_NB_ERB_FREQS: int = 2
    CHUNK_FRAMES: int = 200  # 2.0 seconds per stateless TCN chunk
    LOOKAHEAD_FRAMES: int = 2


class Variant(str, Enum):
    """Available Solo-1 acoustic weight profiles."""

    DIRECT = "direct"
    ORGANIC = "organic"


class ChannelMode(str, Enum):
    """Output channel handling policy."""

    MONO = "mono"
    PRESERVE = "preserve"


class MasteringProfile(float, Enum):
    """Standardized ITU-R BS.1770 integrated loudness targets (LUFS)."""

    INTIMATE = -16.0  # Close-mic voice, dialogue, and narrative
    PRESENCE = -14.0  # High-presence digital streaming
    CINEMA = -23.0    # Wide dynamic range and cinema headroom


@dataclass(frozen=True)
class MasteringConfig:
    """Post-enhancement loudness normalization and true-peak limiting settings."""

    target_lufs: Optional[float] = MasteringProfile.INTIMATE.value
    true_peak_ceiling_dbfs: float = -1.0
    balance_channels_lufs: bool = False
    max_gain_db: float = 24.0

    @classmethod
    def from_profile(
        cls,
        profile: MasteringProfile,
        true_peak_ceiling_dbfs: float = -1.0,
        balance_channels_lufs: bool = False,
    ) -> "MasteringConfig":
        """Create a MasteringConfig from a named MasteringProfile."""
        return cls(
            target_lufs=float(profile.value),
            true_peak_ceiling_dbfs=true_peak_ceiling_dbfs,
            balance_channels_lufs=balance_channels_lufs,
        )

    @classmethod
    def disabled(cls) -> "MasteringConfig":
        """Return a pass-through mastering configuration (no LUFS gain)."""
        return cls(target_lufs=None, true_peak_ceiling_dbfs=-0.1)


@dataclass(frozen=True)
class EnhancementOptions:
    """Per-call inference and mastering options."""

    channel_mode: ChannelMode = ChannelMode.MONO
    mastering: MasteringConfig = MasteringConfig()
