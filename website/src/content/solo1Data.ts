export interface AudioClipMeta {
  id: "direct" | "organic";
  label: string;
  variantFlag: string;
  summary: string;
  originalUrl: string;
  enhancedUrl: string;
  sampleRateHz: number;
  durationSec: number;
  measuredLufs: number;
  truePeakDbfs: number;
  realtimeFactor: number;
}

export interface PipelineStage {
  index: string;
  id: "conditioning" | "tcn" | "mastering";
  title: string;
  subtitle: string;
  summary: string;
  specs: { label: string; value: string }[];
}

export interface IntegrationSnippet {
  id: string;
  label: string;
  runtime: string;
  weightFile: string;
  code: string;
}

export interface WeightFormatRow {
  format: string;
  extension: string;
  precision: string;
  diskSize: string;
  targetRuntime: string;
  artifactPath: string;
}

export interface MasteringProfileSpec {
  name: string;
  lufs: string;
  ceiling: string;
  useCase: string;
}

export const SITE_META = {
  name: "Solo-1",
  org: "Asimov Super Intelligence",
  version: "1.0.0",
  license: "Apache-2.0",
  upstreamAttribution: "DeepFilterNet 3 (MIT License)",
  repoUrl: "https://github.com/asimov-super-intelligence/Solo-1",
  docsBase: "https://github.com/asimov-super-intelligence/Solo-1/blob/main/docs",
};

export const HERO_SPECS = [
  { label: "Sample Rate", value: "48 kHz Full-Band" },
  { label: "Parameters", value: "12,098,703" },
  { label: "Backbone", value: "Stateless 1D TCN" },
  { label: "License", value: "Apache-2.0" },
];

export const AUDIO_CLIPS: AudioClipMeta[] = [
  {
    id: "direct",
    label: "solo-1-direct",
    variantFlag: "direct",
    summary: "Pure vocal isolation. Background hum, keyboard clicks, fans, and harsh room echo fall away to a near-zero silence floor.",
    originalUrl: "./audio/sample-original.wav",
    enhancedUrl: "./audio/sample-direct.wav",
    sampleRateHz: 48000,
    durationSec: 10.0,
    measuredLufs: -16.01,
    truePeakDbfs: -1.0,
    realtimeFactor: 28.4,
  },
  {
    id: "organic",
    label: "solo-1-organic",
    variantFlag: "organic",
    summary: "Preserves natural room air, breath, and human warmth while stripping distracting noise — suited for interviews and treated rooms.",
    originalUrl: "./audio/sample-original.wav",
    enhancedUrl: "./audio/sample-organic.wav",
    sampleRateHz: 48000,
    durationSec: 10.0,
    measuredLufs: -16.04,
    truePeakDbfs: -1.0,
    realtimeFactor: 28.07,
  },
];

export const PIPELINE_STAGES: PipelineStage[] = [
  {
    index: "01",
    id: "conditioning",
    title: "Signal Conditioning & Analysis",
    subtitle: "Polyphase Resampler · Vorbis STFT",
    summary:
      "Any mono or stereo recording at any sample rate is resampled to 48,000 Hz and transformed into 481 complex frequency bins using a Vorbis analysis window.",
    specs: [
      { label: "Sample Rate", value: "48,000 Hz" },
      { label: "FFT Size (N_FFT)", value: "960 samples" },
      { label: "Hop Size", value: "480 samples (10 ms)" },
      { label: "Frequency Bins", value: "481 complex bins" },
    ],
  },
  {
    index: "02",
    id: "tcn",
    title: "Dual-Branch Stateless TCN",
    subtitle: "ERB Gain Mask · 5-Tap Complex FIR",
    summary:
      "Replaces sequential recurrent GRUs with 1D depthwise-separable Temporal Convolutional Network blocks over deterministic 200-frame (2.0 s) windows with 2-frame lookahead.",
    specs: [
      { label: "ERB Branch", value: "32 log-power bands (4.8–24 kHz)" },
      { label: "Deep Filtering", value: "96 complex bins (0–4.8 kHz)" },
      { label: "Chunk Window", value: "200 frames (2.0 s)" },
      { label: "Lookahead", value: "2 frames (20 ms)" },
    ],
  },
  {
    index: "03",
    id: "mastering",
    title: "Reconstruction & Joint Mastering",
    subtitle: "Vorbis iSTFT · ITU-R BS.1770-4",
    summary:
      "Synthesizes phase and magnitude via overlap-add, normalizes integrated K-weighted loudness to target LUFS, and enforces a 4x-oversampled true-peak ceiling.",
    specs: [
      { label: "Loudness Standard", value: "ITU-R BS.1770-4" },
      { label: "True-Peak Limiter", value: "4x-oversampled (-1.0 dBFS)" },
      { label: "Stereo Policy", value: "Mono or Joint Preserve" },
      { label: "Output Format", value: "48 kHz Full-Band WAV" },
    ],
  },
];

export const MASTERING_PROFILES: MasteringProfileSpec[] = [
  {
    name: "INTIMATE",
    lufs: "-16.0 LUFS",
    ceiling: "-1.0 dBFS",
    useCase: "Close-mic voice, podcasts, narration, and tutorials.",
  },
  {
    name: "PRESENCE",
    lufs: "-14.0 LUFS",
    ceiling: "-1.0 dBFS",
    useCase: "High-presence digital streaming and short-form video.",
  },
  {
    name: "CINEMA",
    lufs: "-23.0 LUFS",
    ceiling: "-1.0 dBFS",
    useCase: "Broadcast EBU R128, wide dynamic range, and cinema headroom.",
  },
];

export const INTEGRATIONS: IntegrationSnippet[] = [
  {
    id: "python",
    label: "Python",
    runtime: "solo1 SDK + ONNX Runtime",
    weightFile: "weights/onnx/solo-1-direct.onnx",
    code: `from solo1 import Solo1Enhancer, EnhancementOptions, MasteringProfile, MasteringConfig, ChannelMode

enhancer = Solo1Enhancer(variant="direct")
opts = EnhancementOptions(
    channel_mode=ChannelMode.PRESERVE,
    mastering=MasteringConfig.from_profile(MasteringProfile.INTIMATE),
)
result = enhancer.enhance_file("raw_voice.wav", "solo1_master.wav", options=opts)
print(f"RTF: {result.realtime_factor:.1f}x | LUFS: {result.measured_lufs:.2f}")`,
  },
  {
    id: "swift",
    label: "Swift",
    runtime: "Core ML + Apple Neural Engine",
    weightFile: "weights/coreml/solo-1-direct.mlmodelc",
    code: `import CoreML

let config = MLModelConfiguration()
config.computeUnits = .all // Dispatches to Apple Neural Engine (ANE)

let modelURL = Bundle.main.url(forResource: "solo-1-direct", withExtension: "mlmodelc")!
let model = try MLModel(contentsOf: modelURL, configuration: config)

// Static batch = 4 (8.0 s per ANE dispatch), Float16 NCHW tensors
let input = try MLDictionaryFeatureProvider(dictionary: [
    "spec": MLFeatureValue(multiArray: spec),
    "feat_erb": MLFeatureValue(multiArray: featErb),
    "feat_spec": MLFeatureValue(multiArray: featSpec),
])
let output = try model.prediction(from: input)`,
  },
  {
    id: "kotlin",
    label: "Kotlin",
    runtime: "TFLite + XNNPACK / NNAPI",
    weightFile: "weights/tflite/solo-1-direct.tflite",
    code: `import org.tensorflow.lite.Interpreter

val options = Interpreter.Options().apply {
    setNumThreads(4)
    setUseXNNPACK(true)
}
val interpreter = Interpreter(loadModelFile("solo-1-direct.tflite"), options)

val inputs = arrayOf<Any>(specBuffer, featErbBuffer, featSpecBuffer)
val specEnhanced = Array(1) { Array(1) { Array(200) { Array(481) { FloatArray(2) } } } }
val outputs = hashMapOf<Int, Any>(0 to specEnhanced)

interpreter.runForMultipleInputsOutputs(inputs, outputs)`,
  },
  {
    id: "ts",
    label: "TypeScript",
    runtime: "onnxruntime-web (WebGPU / WASM)",
    weightFile: "weights/onnx/solo-1-direct.onnx",
    code: `import * as ort from "onnxruntime-web";

const session = await ort.InferenceSession.create("./solo-1-direct.onnx", {
  executionProviders: ["webgpu", "wasm"],
});

const feeds = {
  spec: new ort.Tensor("float32", specData, [1, 1, 200, 481, 2]),
  feat_erb: new ort.Tensor("float32", featErbData, [1, 1, 200, 32]),
  feat_spec: new ort.Tensor("float32", featSpecData, [1, 1, 200, 96, 2]),
};

const results = await session.run(feeds);
const specEnhanced = results.spec_enhanced.data as Float32Array;`,
  },
  {
    id: "cpp",
    label: "C++",
    runtime: "onnxruntime_cxx_api",
    weightFile: "weights/onnx/solo-1-direct.onnx",
    code: `#include <onnxruntime_cxx_api.h>

Ort::Env env(ORT_LOGGING_LEVEL_WARNING, "solo1");
Ort::SessionOptions opts;
opts.SetGraphOptimizationLevel(GraphOptimizationLevel::ORT_ENABLE_ALL);
Ort::Session session(env, L"weights/onnx/solo-1-direct.onnx", opts);

const char* inNames[] = {"spec", "feat_erb", "feat_spec"};
const char* outNames[] = {"spec_enhanced"};
auto outputs = session.Run(Ort::RunOptions{nullptr}, inNames, inputs.data(), 3, outNames, 1);`,
  },
  {
    id: "rust",
    label: "Rust",
    runtime: "ort crate (v2.0)",
    weightFile: "weights/onnx/solo-1-direct.onnx",
    code: `use ort::{session::Session, value::Tensor};

fn run_chunk(session: &mut Session, spec: Vec<f32>, erb: Vec<f32>, df: Vec<f32>) -> ort::Result<Vec<f32>> {
    let outputs = session.run(ort::inputs![
        "spec" => Tensor::from_array(([1usize, 1, 200, 481, 2], spec))?,
        "feat_erb" => Tensor::from_array(([1usize, 1, 200, 32], erb))?,
        "feat_spec" => Tensor::from_array(([1usize, 1, 200, 96, 2], df))?,
    ])?;
    let (_, data) = outputs["spec_enhanced"].try_extract_tensor::<f32>()?;
    Ok(data.to_vec())
}`,
  },
  {
    id: "go",
    label: "Go",
    runtime: "onnxruntime_go",
    weightFile: "weights/onnx/solo-1-direct.onnx",
    code: `session, _ := ort.NewAdvancedSession(
    "weights/onnx/solo-1-direct.onnx",
    []string{"spec", "feat_erb", "feat_spec"},
    []string{"spec_enhanced"},
    []ort.Value{specTensor, erbTensor, dfTensor},
    []ort.Value{outTensor},
    nil,
)
_ = session.Run()
enhanced := outTensor.GetData()`,
  },
  {
    id: "csharp",
    label: "C#",
    runtime: "Microsoft.ML.OnnxRuntime",
    weightFile: "weights/onnx/solo-1-direct.onnx",
    code: `using var session = new InferenceSession("weights/onnx/solo-1-direct.onnx");
var inputs = new List<NamedOnnxValue>
{
    NamedOnnxValue.CreateFromTensor("spec", new DenseTensor<float>(specData, new[] { 1, 1, 200, 481, 2 })),
    NamedOnnxValue.CreateFromTensor("feat_erb", new DenseTensor<float>(erbData, new[] { 1, 1, 200, 32 })),
    NamedOnnxValue.CreateFromTensor("feat_spec", new DenseTensor<float>(dfData, new[] { 1, 1, 200, 96, 2 })),
};
using var results = session.Run(inputs);`,
  },
];

export const WEIGHT_FORMATS: WeightFormatRow[] = [
  {
    format: "ONNX (opset 17)",
    extension: ".onnx",
    precision: "float16 weights, float32 I/O",
    diskSize: "24.8 MB",
    targetRuntime: "CPU / GPU / Web via ONNX Runtime",
    artifactPath: "weights/onnx/solo-1-{variant}.onnx",
  },
  {
    format: "Solo-1 Kernel v1",
    extension: ".soloker",
    precision: "float16, 64-byte aligned",
    diskSize: "24.2 MB",
    targetRuntime: "Native SOLK zero-copy mmap kernels",
    artifactPath: "weights/soloker/solo-1-{variant}.soloker",
  },
  {
    format: "Core ML",
    extension: ".mlmodelc",
    precision: "6-bit palettized float16",
    diskSize: "9.1 MB",
    targetRuntime: "Apple Neural Engine (iOS 16+ / macOS 13+)",
    artifactPath: "weights/coreml/solo-1-{variant}.mlmodelc",
  },
  {
    format: "TensorFlow Lite",
    extension: ".tflite",
    precision: "float32 (TFL3 FlatBuffer)",
    diskSize: "49.3 MB",
    targetRuntime: "Android / Edge via XNNPACK & NNAPI",
    artifactPath: "weights/tflite/solo-1-{variant}.tflite",
  },
];
