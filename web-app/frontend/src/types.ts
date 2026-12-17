export type VariantType = "direct" | "organic";
export type MasteringProfileType = "intimate" | "presence" | "cinema" | "custom" | "disabled";
export type ChannelModeType = "mono" | "preserve";
export type NavSection = "studio" | "presets" | "batch" | "settings";

export interface BrandConfig {
  brandName: string;
  tagline: string;
  monogram: string;
  logoUrl: string;
  seedColor: string;
  themeMode: "light" | "dark";
  supportUrl: string;
  showModelBadge: boolean;
  modelLabel: string;
}

export interface HealthStatus {
  status: "ready" | "weights_missing" | string;
  sampleRate: number;
  chunkFrames: number;
  availableVariants: VariantType[];
  ffmpegAvailable: boolean;
}

export interface SessionRecord {
  id: string;
  filename: string;
  created_at: number;
  variant: VariantType;
  profile: MasteringProfileType;
  channel_mode: ChannelModeType;
  duration_sec: number;
  input_sample_rate: number;
  input_channels: number;
  output_channels: number;
  input_lufs: number;
  output_lufs: number;
  input_true_peak_dbfs: number;
  output_true_peak_dbfs: number;
  model_predict_sec: number;
  total_sec: number;
  realtime_factor: number;
  input_peaks: number[];
  output_peaks: number[];
  originalUrl: string;
  enhancedUrl: string;
  active: boolean;
}

export interface EnhancementParams {
  variant: VariantType;
  profile: MasteringProfileType;
  customLufs: number;
  truePeakDb: number;
  channelMode: ChannelModeType;
  balanceChannels: boolean;
}

export interface BatchItem {
  localId: string;
  file: File;
  status: "queued" | "processing" | "done" | "error";
  error?: string;
  session?: SessionRecord;
}
