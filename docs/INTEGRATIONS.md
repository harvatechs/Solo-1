# Solo-1 Multi-Language, Platform & Hardware Integration Guide

**By Asimov Super Intelligence** · **License:** Apache-2.0

Solo-1 ships four production weight formats so you can embed full-band speech enhancement into mobile apps, web apps, desktop software, backend services, and edge hardware:

| Target Platform | Recommended Format | Weight File |
| --- | --- | --- |
| Python / Server / Desktop | ONNX | `weights/onnx/solo-1-direct.onnx` |
| Native Kernel / Embedded | `.soloker` v1 (`SOLK`) | `weights/soloker/solo-1-direct.soloker` |
| iOS / macOS / visionOS (ANE) | Core ML | `weights/coreml/solo-1-direct.mlmodelc` |
| Android / Mobile / Edge | TFLite | `weights/tflite/solo-1-direct.tflite` |
| Web Browser (WASM / WebGPU) | ONNX | `weights/onnx/solo-1-direct.onnx` |
| C++ / Rust / Go / C# / Unity | ONNX | `weights/onnx/solo-1-direct.onnx` |

> **Pre/Post-Processing Contract:** All runtimes share the same full-band STFT (`SAMPLE_RATE=48000`, `N_FFT=960`, `HOP_SIZE=480`, Vorbis window, 200-frame chunks, 32 ERB bands, 96 DF bins). See [DEVELOPER_GUIDE.md](DEVELOPER_GUIDE.md#4-dsp--tensor-contract-multi-runtime-integration) for the exact math.

---

## 1. Python (`solo1` SDK & `.soloker` Inspector)

```python
from solo1 import Solo1Enhancer, EnhancementOptions, MasteringProfile, MasteringConfig, ChannelMode

enhancer = Solo1Enhancer(variant="direct")
opts = EnhancementOptions(
    channel_mode=ChannelMode.PRESERVE,
    mastering=MasteringConfig.from_profile(MasteringProfile.INTIMATE),
)
result = enhancer.enhance_file("raw.wav", "mastered.wav", options=opts)
```

---

## 2. Swift (iOS / macOS / Apple Neural Engine - Core ML)

Use `weights/coreml/solo-1-direct.mlmodelc` (6-bit palettized float16, 9.1 MB). Core ML uses static `batch = 4` (`8.0 s` per ANE dispatch) with NCHW-ordered tensors.

```swift
import CoreML

let config = MLModelConfiguration()
config.computeUnits = .all // Dispatches to Apple Neural Engine (ANE)

let modelURL = Bundle.main.url(forResource: "solo-1-direct", withExtension: "mlmodelc")!
let model = try MLModel(contentsOf: modelURL, configuration: config)

// Shapes (Float16): spec [4, 2, 481, 200], feat_erb [4, 1, 32, 200], feat_spec [4, 2, 96, 200]
let spec = try MLMultiArray(shape: [4, 2, 481, 200], dataType: .float16)
let featErb = try MLMultiArray(shape: [4, 1, 32, 200], dataType: .float16)
let featSpec = try MLMultiArray(shape: [4, 2, 96, 200], dataType: .float16)

let input = try MLDictionaryFeatureProvider(dictionary: [
    "spec": MLFeatureValue(multiArray: spec),
    "feat_erb": MLFeatureValue(multiArray: featErb),
    "feat_spec": MLFeatureValue(multiArray: featSpec),
])
let output = try model.prediction(from: input)
let specEnhanced = output.featureValue(for: "spec_enhanced")!.multiArrayValue!
```

---

## 3. Kotlin (Android - TensorFlow Lite + XNNPACK / NNAPI)

Use `weights/tflite/solo-1-direct.tflite` (49.3 MB, `float32`).

```kotlin
import org.tensorflow.lite.Interpreter

val options = Interpreter.Options().apply {
    setNumThreads(4)
    setUseXNNPACK(true)
}
val interpreter = Interpreter(loadModelFile("solo-1-direct.tflite"), options)

// Inputs: spec [1,1,200,481,2], feat_erb [1,1,200,32], feat_spec [1,1,200,96,2]
val inputs = arrayOf<Any>(specBuffer, featErbBuffer, featSpecBuffer)
val specEnhanced = Array(1) { Array(1) { Array(200) { Array(481) { FloatArray(2) } } } }
val outputs = hashMapOf<Int, Any>(0 to specEnhanced)

interpreter.runForMultipleInputsOutputs(inputs, outputs)
```

---

## 4. JavaScript / TypeScript (Web Browser & Node.js)

Use `onnxruntime-web` (WASM/WebGPU) in browsers or `onnxruntime-node` in Node.js with `weights/onnx/solo-1-direct.onnx`.

```ts
import * as ort from "onnxruntime-web"; // or "onnxruntime-node"

const session = await ort.InferenceSession.create("./solo-1-direct.onnx", {
  executionProviders: ["webgpu", "wasm"], // ["cpu"] in Node.js
});

const feeds = {
  spec: new ort.Tensor("float32", specData, [1, 1, 200, 481, 2]),
  feat_erb: new ort.Tensor("float32", featErbData, [1, 1, 200, 32]),
  feat_spec: new ort.Tensor("float32", featSpecData, [1, 1, 200, 96, 2]),
};

const results = await session.run(feeds);
const specEnhanced = results.spec_enhanced.data as Float32Array;
```

---

## 5. C / C++ (Desktop Software, DAW VST3/AU Plugins, Linux/Windows)

Link `onnxruntime` C++ API (`#include <onnxruntime_cxx_api.h>`).

```cpp
#include <onnxruntime_cxx_api.h>
#include <array>
#include <vector>

Ort::Env env(ORT_LOGGING_LEVEL_WARNING, "solo1");
Ort::SessionOptions opts;
opts.SetGraphOptimizationLevel(GraphOptimizationLevel::ORT_ENABLE_ALL);
Ort::Session session(env, L"weights/onnx/solo-1-direct.onnx", opts);

Ort::MemoryInfo mem = Ort::MemoryInfo::CreateCpu(OrtArenaAllocator, OrtMemTypeDefault);
std::array<int64_t, 5> specShape{1, 1, 200, 481, 2};
std::array<int64_t, 4> erbShape{1, 1, 200, 32};
std::array<int64_t, 5> dfShape{1, 1, 200, 96, 2};

std::vector<Ort::Value> inputs;
inputs.push_back(Ort::Value::CreateTensor<float>(mem, specBuf.data(), specBuf.size(), specShape.data(), 5));
inputs.push_back(Ort::Value::CreateTensor<float>(mem, erbBuf.data(), erbBuf.size(), erbShape.data(), 4));
inputs.push_back(Ort::Value::CreateTensor<float>(mem, dfBuf.data(), dfBuf.size(), dfShape.data(), 5));

const char* inNames[] = {"spec", "feat_erb", "feat_spec"};
const char* outNames[] = {"spec_enhanced"};
auto outputs = session.Run(Ort::RunOptions{nullptr}, inNames, inputs.data(), 3, outNames, 1);
```

---

## 6. Rust (High-Performance CLI & Audio Daemons)

Use the `ort` crate (`ort = "2.0"`).

```rust
use ort::{session::Session, value::Tensor};

fn run_chunk(session: &mut Session, spec: Vec<f32>, erb: Vec<f32>, df: Vec<f32>) -> ort::Result<Vec<f32>> {
    let outputs = session.run(ort::inputs![
        "spec" => Tensor::from_array(([1usize, 1, 200, 481, 2], spec))?,
        "feat_erb" => Tensor::from_array(([1usize, 1, 200, 32], erb))?,
        "feat_spec" => Tensor::from_array(([1usize, 1, 200, 96, 2], df))?,
    ])?;
    let (_, data) = outputs["spec_enhanced"].try_extract_tensor::<f32>()?;
    Ok(data.to_vec())
}
```

---

## 7. Go (Backend Microservices)

Use `github.com/yalue/onnxruntime_go`.

```go
specTensor, _ := ort.NewTensor(ort.NewShape(1, 1, 200, 481, 2), specData)
erbTensor, _  := ort.NewTensor(ort.NewShape(1, 1, 200, 32), erbData)
dfTensor, _   := ort.NewTensor(ort.NewShape(1, 1, 200, 96, 2), dfData)
outTensor, _  := ort.NewEmptyTensor[float32](ort.NewShape(1, 1, 200, 481, 2))

session, _ := ort.NewAdvancedSession(
    "weights/onnx/solo-1-direct.onnx",
    []string{"spec", "feat_erb", "feat_spec"},
    []string{"spec_enhanced"},
    []ort.Value{specTensor, erbTensor, dfTensor},
    []ort.Value{outTensor},
    nil,
)
_ = session.Run()
enhanced := outTensor.GetData()
```

---

## 8. C# / .NET (Windows Desktop, MAUI & Unity)

Use `Microsoft.ML.OnnxRuntime` NuGet package.

```csharp
using Microsoft.ML.OnnxRuntime;
using Microsoft.ML.OnnxRuntime.Tensors;

using var session = new InferenceSession("weights/onnx/solo-1-direct.onnx");
var inputs = new List<NamedOnnxValue>
{
    NamedOnnxValue.CreateFromTensor("spec", new DenseTensor<float>(specData, new[] { 1, 1, 200, 481, 2 })),
    NamedOnnxValue.CreateFromTensor("feat_erb", new DenseTensor<float>(erbData, new[] { 1, 1, 200, 32 })),
    NamedOnnxValue.CreateFromTensor("feat_spec", new DenseTensor<float>(dfData, new[] { 1, 1, 200, 96, 2 })),
};
using var results = session.Run(inputs);
var enhanced = results.First().AsEnumerable<float>().ToArray();
```

---

## 9. Hardware, Embedded & Edge DSP Architecture

| Hardware Target | Recommended Runtime & Weight | Precision | Key Tuning Notes |
| --- | --- | --- | --- |
| **Apple Silicon / ANE** | Core ML (`solo-1-*.mlmodelc`) | 6-bit palettized fp16 | `batch = 4` (8 s/dispatch); pre-warm `MLModel` at app launch |
| **Android SoC / Hexagon NPU** | TFLite (`solo-1-*.tflite`) | fp32 / XNNPACK | Pin 4 big cores or enable NNAPI delegate for NPU offload |
| **Custom Edge Kernel** | `.soloker` v1 (`SOLK`) | fp16, 64B aligned | Zero-copy mmap tensor loading (`weights/soloker/*.soloker`) |
| **Raspberry Pi 4/5 / ARM64 Linux** | ONNX Runtime (`solo-1-*.onnx`) | fp16 weights / fp32 I/O | Enable `ORT_ENABLE_ALL`, set `intra_op_num_threads=4` |
| **NVIDIA Jetson / Edge GPU** | ONNX Runtime + TensorRT/CUDA EP | fp16 | Enable TRT fp16 engine caching |
| **Streaming Ring-Buffer DSP** | Any | N/A | Buffer `96,000` samples (200 frames) + `480`-sample overlap-add tail for zero-click continuous audio |
