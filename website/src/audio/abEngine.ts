export type ABChannel = "original" | "enhanced";

export interface ABEngineCallbacks {
  onTimeUpdate: (currentSec: number, durationSec: number) => void;
  onStateChange: (isPlaying: boolean) => void;
  onError: (message: string) => void;
}

/**
 * Sample-aligned Web Audio API A/B playback engine.
 * Keeps Original and Enhanced buffers synchronized to the exact sample offset
 * and crossfades gains smoothly (12 ms) to avoid switching clicks.
 */
export class ABPlaybackEngine {
  private ctx: AudioContext | null = null;
  private origBuffer: AudioBuffer | null = null;
  private enhBuffer: AudioBuffer | null = null;
  private origGain: GainNode | null = null;
  private enhGain: GainNode | null = null;
  private analyser: AnalyserNode | null = null;
  private origSource: AudioBufferSourceNode | null = null;
  private enhSource: AudioBufferSourceNode | null = null;

  private activeChannel: ABChannel = "enhanced";
  private isPlaying = false;
  private startCtxTime = 0;
  private pauseOffsetSec = 0;
  private rafId: number | null = null;
  private callbacks: ABEngineCallbacks;

  constructor(callbacks: ABEngineCallbacks) {
    this.callbacks = callbacks;
  }

  private ensureContext(): AudioContext {
    if (!this.ctx) {
      const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
      this.ctx = new AudioCtx();
      this.analyser = this.ctx.createAnalyser();
      this.analyser.fftSize = 1024;
      this.analyser.smoothingTimeConstant = 0.78;
      this.analyser.connect(this.ctx.destination);

      this.origGain = this.ctx.createGain();
      this.enhGain = this.ctx.createGain();
      this.origGain.connect(this.analyser);
      this.enhGain.connect(this.analyser);
      this.applyChannelGains(true);
    }
    return this.ctx;
  }

  async loadPair(originalUrl: string, enhancedUrl: string): Promise<Float32Array> {
    this.stop();
    const ctx = this.ensureContext();
    const [origRes, enhRes] = await Promise.all([fetch(originalUrl), fetch(enhancedUrl)]);
    if (!origRes.ok || !enhRes.ok) {
      throw new Error("Unable to load audio samples.");
    }
    const [origArr, enhArr] = await Promise.all([origRes.arrayBuffer(), enhRes.arrayBuffer()]);
    const [origBuf, enhBuf] = await Promise.all([
      ctx.decodeAudioData(origArr),
      ctx.decodeAudioData(enhArr),
    ]);
    this.origBuffer = origBuf;
    this.enhBuffer = enhBuf;
    this.pauseOffsetSec = 0;
    this.callbacks.onTimeUpdate(0, this.getDuration());
    return this.computeWaveformPeaks(enhBuf, 160);
  }

  getDuration(): number {
    return this.enhBuffer?.duration ?? this.origBuffer?.duration ?? 0;
  }

  getChannel(): ABChannel {
    return this.activeChannel;
  }

  setChannel(channel: ABChannel): void {
    this.activeChannel = channel;
    this.applyChannelGains(false);
  }

  private applyChannelGains(immediate: boolean): void {
    if (!this.ctx || !this.origGain || !this.enhGain) return;
    const now = this.ctx.currentTime;
    const origTarget = this.activeChannel === "original" ? 1 : 0;
    const enhTarget = this.activeChannel === "enhanced" ? 1 : 0;

    if (immediate) {
      this.origGain.gain.setValueAtTime(origTarget, now);
      this.enhGain.gain.setValueAtTime(enhTarget, now);
    } else {
      this.origGain.gain.setTargetAtTime(origTarget, now, 0.008);
      this.enhGain.gain.setTargetAtTime(enhTarget, now, 0.008);
    }
  }

  async play(): Promise<void> {
    if (!this.origBuffer || !this.enhBuffer) return;
    const ctx = this.ensureContext();
    if (ctx.state === "suspended") {
      await ctx.resume();
    }
    this.stopSources();

    const duration = this.getDuration();
    if (this.pauseOffsetSec >= duration - 0.02) {
      this.pauseOffsetSec = 0;
    }

    const origSrc = ctx.createBufferSource();
    const enhSrc = ctx.createBufferSource();
    origSrc.buffer = this.origBuffer;
    enhSrc.buffer = this.enhBuffer;
    origSrc.connect(this.origGain!);
    enhSrc.connect(this.enhGain!);

    const offset = this.pauseOffsetSec;
    this.startCtxTime = ctx.currentTime - offset;

    enhSrc.onended = () => {
      if (this.isPlaying) {
        const elapsed = ctx.currentTime - this.startCtxTime;
        if (elapsed >= duration - 0.05) {
          this.pauseOffsetSec = 0;
          this.isPlaying = false;
          this.callbacks.onStateChange(false);
          this.callbacks.onTimeUpdate(0, duration);
          this.cancelRaf();
        }
      }
    };

    origSrc.start(0, offset);
    enhSrc.start(0, offset);
    this.origSource = origSrc;
    this.enhSource = enhSrc;
    this.isPlaying = true;
    this.callbacks.onStateChange(true);
    this.startRaf();
  }

  pause(): void {
    if (!this.isPlaying || !this.ctx) return;
    this.pauseOffsetSec = Math.min(this.getDuration(), this.ctx.currentTime - this.startCtxTime);
    this.stopSources();
    this.isPlaying = false;
    this.callbacks.onStateChange(false);
    this.cancelRaf();
  }

  seek(timeSec: number): void {
    const duration = this.getDuration();
    const clamped = Math.max(0, Math.min(duration, timeSec));
    this.pauseOffsetSec = clamped;
    this.callbacks.onTimeUpdate(clamped, duration);
    if (this.isPlaying) {
      void this.play();
    }
  }

  stop(): void {
    this.stopSources();
    this.isPlaying = false;
    this.pauseOffsetSec = 0;
    this.cancelRaf();
    this.callbacks.onStateChange(false);
  }

  getFrequencyData(target: Uint8Array<ArrayBuffer>): boolean {
    if (!this.analyser || !this.isPlaying) return false;
    this.analyser.getByteFrequencyData(target);
    return true;
  }

  dispose(): void {
    this.stop();
    if (this.ctx) {
      void this.ctx.close();
      this.ctx = null;
    }
  }

  private stopSources(): void {
    try {
      this.origSource?.stop();
    } catch {
      /* already stopped */
    }
    try {
      this.enhSource?.stop();
    } catch {
      /* already stopped */
    }
    this.origSource = null;
    this.enhSource = null;
  }

  private startRaf(): void {
    this.cancelRaf();
    const tick = () => {
      if (!this.isPlaying || !this.ctx) return;
      const elapsed = Math.min(this.getDuration(), this.ctx.currentTime - this.startCtxTime);
      this.callbacks.onTimeUpdate(elapsed, this.getDuration());
      this.rafId = requestAnimationFrame(tick);
    };
    this.rafId = requestAnimationFrame(tick);
  }

  private cancelRaf(): void {
    if (this.rafId !== null) {
      cancelAnimationFrame(this.rafId);
      this.rafId = null;
    }
  }

  private computeWaveformPeaks(buffer: AudioBuffer, bars: number): Float32Array {
    const data = buffer.getChannelData(0);
    const peaks = new Float32Array(bars);
    const blockSize = Math.max(1, Math.floor(data.length / bars));
    let maxPeak = 0.001;
    for (let i = 0; i < bars; i++) {
      const start = i * blockSize;
      const end = Math.min(data.length, start + blockSize);
      let peak = 0;
      for (let j = start; j < end; j++) {
        const v = Math.abs(data[j]);
        if (v > peak) peak = v;
      }
      peaks[i] = peak;
      if (peak > maxPeak) maxPeak = peak;
    }
    for (let i = 0; i < bars; i++) {
      peaks[i] = peaks[i] / maxPeak;
    }
    return peaks;
  }
}
