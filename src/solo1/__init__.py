"""Solo-1 by Asimov Super Intelligence — Edge-Native Full-Band Speech Enhancement."""

from solo1.config import (
    ChannelMode,
    EnhancementOptions,
    MasteringConfig,
    MasteringProfile,
    ModelConstants,
    Variant,
)
from solo1.engine import (
    EnhancementResult,
    Solo1Enhancer,
    default_model_path,
    enhance_array,
    enhance_file,
)
from solo1.soloker import SolokerHeader, SolokerTensorEntry, inspect_soloker

__version__ = "1.0.0"
__author__ = "Asimov Super Intelligence"

__all__ = [
    "ChannelMode",
    "EnhancementOptions",
    "EnhancementResult",
    "MasteringConfig",
    "MasteringProfile",
    "ModelConstants",
    "Solo1Enhancer",
    "SolokerHeader",
    "SolokerTensorEntry",
    "Variant",
    "__author__",
    "__version__",
    "default_model_path",
    "enhance_array",
    "enhance_file",
    "inspect_soloker",
]
