"""Command-line interface for Solo-1 by Asimov Super Intelligence."""

from __future__ import annotations

import argparse
import sys
from pathlib import Path
from typing import List, Optional

from solo1.config import ChannelMode, EnhancementOptions, MasteringConfig, MasteringProfile, Variant
from solo1.engine import Solo1Enhancer


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="solo1-enhance",
        description="Solo-1 by Asimov Super Intelligence — Edge-native full-band speech enhancement.",
    )
    parser.add_argument("input", type=Path, help="Path to input audio file (WAV/FLAC/OGG).")
    parser.add_argument("output", type=Path, help="Path to write enhanced full-band WAV file.")
    parser.add_argument(
        "--variant",
        choices=[v.value for v in Variant],
        default=Variant.DIRECT.value,
        help="Acoustic profile: 'direct' (pure vocal isolation, default) or 'organic' (preserves room air).",
    )
    parser.add_argument(
        "--profile",
        choices=["intimate", "presence", "cinema", "raw"],
        default="intimate",
        help="ITU-R BS.1770 loudness mastering profile (default: intimate at -16 LUFS).",
    )
    parser.add_argument(
        "--stereo",
        action="store_true",
        help="Preserve stereo channels instead of downmixing to mono.",
    )
    parser.add_argument(
        "--balance-channels",
        action="store_true",
        help="Balance left/right loudness before joint stereo mastering.",
    )
    parser.add_argument(
        "--model-path",
        type=Path,
        default=None,
        help="Optional explicit path to a Solo-1 .onnx weight file.",
    )
    return parser


def main(argv: Optional[List[str]] = None) -> int:
    args = build_parser().parse_args(argv)
    profile_map = {
        "intimate": MasteringConfig.from_profile(MasteringProfile.INTIMATE, balance_channels_lufs=args.balance_channels),
        "presence": MasteringConfig.from_profile(MasteringProfile.PRESENCE, balance_channels_lufs=args.balance_channels),
        "cinema": MasteringConfig.from_profile(MasteringProfile.CINEMA, balance_channels_lufs=args.balance_channels),
        "raw": MasteringConfig.disabled(),
    }
    options = EnhancementOptions(
        channel_mode=ChannelMode.PRESERVE if args.stereo else ChannelMode.MONO,
        mastering=profile_map[args.profile],
    )
    enhancer = Solo1Enhancer(variant=args.variant, model_path=args.model_path)
    res = enhancer.enhance_file(args.input, args.output, options=options)
    print(
        f"[Solo-1 | {res.variant.value}] {args.output} | "
        f"dur={res.duration_sec:.2f}s | rtf={res.realtime_factor:.2f}x | "
        f"LUFS={res.measured_lufs:.2f} | TP={res.measured_true_peak_dbfs:.2f} dBFS"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
