"""Reader and validator for Asimov Super Intelligence .soloker v1 binary kernel files."""

from __future__ import annotations

import struct
from dataclasses import dataclass
from pathlib import Path
from typing import List

SOLOKER_MAGIC = b"SOLK"


@dataclass(frozen=True)
class SolokerTensorEntry:
    """Single tensor descriptor inside a .soloker kernel archive."""

    name: str
    offset: int
    size: int


@dataclass(frozen=True)
class SolokerHeader:
    """Parsed header and tensor table of a .soloker v1 kernel file."""

    magic: bytes
    version: int
    flags: int
    alignment: int
    num_tensors: int
    tensors: List[SolokerTensorEntry]


def inspect_soloker(path: Path) -> SolokerHeader:
    """Parse and validate a .soloker v1 binary kernel file."""
    data = Path(path).read_bytes()
    if len(data) < 24:
        raise ValueError(f"Invalid .soloker file (too small): {path}")

    magic, version, flags, alignment, num_tensors = struct.unpack_from("<4sIIIQ", data, 0)
    if magic != SOLOKER_MAGIC:
        raise ValueError(f"Invalid .soloker magic {magic!r}; expected {SOLOKER_MAGIC!r}")

    pos = 24
    entries: List[SolokerTensorEntry] = []
    for _ in range(num_tensors):
        name_len = struct.unpack_from("<H", data, pos)[0]
        pos += 2
        name = data[pos : pos + name_len].decode("utf-8")
        pos += name_len
        offset, size = struct.unpack_from("<QQ", data, pos)
        pos += 16
        if offset + size > len(data):
            raise ValueError(f"Corrupt .soloker tensor bounds for {name}: {offset}+{size} > {len(data)}")
        entries.append(SolokerTensorEntry(name=name, offset=offset, size=size))

    return SolokerHeader(
        magic=magic,
        version=version,
        flags=flags,
        alignment=alignment,
        num_tensors=num_tensors,
        tensors=entries,
    )
