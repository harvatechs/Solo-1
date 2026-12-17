# Solo-1 Byte-Level Binary & Metadata Specification

**Asimov Super Intelligence**  
**Scope:** End-to-end binary format, tensor schema, and metadata specification for all four Solo-1 distribution formats (`ONNX`, `.soloker`, `TFLite`, `Core ML`) in `weights/`.

---

## 1. ONNX (`weights/onnx/*.onnx`)

- **Files**: `solo-1-direct.onnx` and `solo-1-organic.onnx` (`~24.8 MB`), float16 initializer weights, float32 I/O.
- **Format**: ONNX IR v8, Opset 17, 1,908 graph nodes, 268 initializers, **12,098,703** total parameters.
- **Op Histogram**:
  - `Constant`: 713, `Reshape`: 181, `Add`: 152, `Mul`: 141, `Conv`: 102, `Shape`: 69, `Concat`: 67, `Transpose`: 62, `Slice`: 59, `Cast`: 45, `Gather`: 44, `ConstantOfShape`: 40, `Div`: 40, `Erf`: 40, `InstanceNormalization`: 40, `Pad`: 40, `Unsqueeze`: 23, `Relu`: 20, `MatMul`: 11, `Einsum`: 8, `Sub`: 5, `ConvTranspose`: 2, `Squeeze`: 2, `Sigmoid`: 1, `Tanh`: 1.
- **Input / Output Schema**:
  - `spec`: `float32[1, 1, 200, 481, 2]`
  - `feat_erb`: `float32[1, 1, 200, 32]`
  - `feat_spec`: `float32[1, 1, 200, 96, 2]`
  - `spec_enhanced`: `float32[1, 1, 200, 481, 2]`
- **Embedded Metadata**:
  - `producer_name` = `"Asimov Super Intelligence"`, `producer_version` = `"1.0.0"`, `domain` = `"ai.asimov.solo1"`, `model_version` = `1`, `graph.name` = `"solo1_direct"` / `"solo1_organic"`, plus 11 `metadata_props` keys (`model_name`, `variant`, `vendor`, `version`, `sample_rate`, `n_fft`, `hop_size`, `nb_erb`, `nb_df`, `chunk_frames`, `base_architecture`).

---

## 2. Solo-1 Kernel Format (`weights/soloker/*.soloker`)

- **Files**: `solo-1-direct.soloker` and `solo-1-organic.soloker` (`24,210,368` bytes), fp16 weights for zero-copy mmap edge loaders.
- **Binary Header Layout (Little-Endian, 24 bytes)**:
  - `0x00..0x03`: Magic `53 4f 4c 4b` (`"SOLK"`)
  - `0x04..0x07`: `uint32` version = `1`
  - `0x08..0x0b`: `uint32` flags = `0`
  - `0x0c..0x0f`: `uint32` data alignment = `64` (`0x40`)
  - `0x10..0x17`: `uint64` `num_tensors` = `268`
  - `0x18..`: 268 tensor directory entries (`[uint16 name_len][utf8 name][uint64 offset][uint64 size]`), each tensor payload 64-byte aligned.

---

## 3. TensorFlow Lite (`weights/tflite/*.tflite`)

- **Files**: `solo-1-direct.tflite` and `solo-1-organic.tflite` (`49,285,108` bytes / `47.00 MiB`), float32 weights.
- **Header**: Bytes `0x04..0x07` = `54 46 4c 33` (`"TFL3"` FlatBuffer magic).
- **Subgraph / Signature Identifier (`0x2e60b94`)**:
  - `solo-1-direct.tflite`: `0c 00 00 00` (uint32 len = 12) + `"solo1-direct"` + `00 00 00 00`
  - `solo-1-organic.tflite`: `0d 00 00 00` (uint32 len = 13) + `"solo1-organic"` + `00 00 00`

---

## 4. Core ML (`weights/coreml/*.mlmodelc` & `.mlmodelc.zip`)

- **MIL Program (`model.mil`)**: `273,102` bytes (`1,480` lines), `program(1.0)` targeting `ios16`, `func main<ios16>(feat_erb: [4,1,32,200], feat_spec: [4,2,96,200], spec: [4,2,481,200]) -> (spec_enhanced: [4,2,481,200])`.
- **Weights (`weights/weight.bin`)**: `9,114,304` bytes, 6-bit palettized fp16 (`Ios16.constexprLutToDense` x 63).
- **Metadata (`metadata.json`)**:
  - `generatedClassName`: `"solo1_direct_ane_b4_palette6"` / `"solo1_organic_ane_b4_palette6"`
  - `userDefinedMetadata`: includes `ai.asimov.model = "Solo-1"`, `ai.asimov.variant`, `ai.asimov.vendor = "Asimov Super Intelligence"`, `ai.asimov.version = "1.0.0"`.
- **Archive Packaging**: `.mlmodelc.zip` bundles contain only the 5 compiled model files (`metadata.json`, `model.mil`, `coremldata.bin`, `analytics/coremldata.bin`, `weights/weight.bin`).
