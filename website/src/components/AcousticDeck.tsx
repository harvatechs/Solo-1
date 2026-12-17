import { useEffect, useRef, useState } from "react";
import { Pause, Play, Volume2 } from "lucide-react";
import { ABChannel, ABPlaybackEngine } from "../audio/abEngine";
import { AUDIO_CLIPS, AudioClipMeta } from "../content/solo1Data";
import "./AcousticDeck.css";

function formatTime(sec: number): string {
  const s = Math.max(0, sec);
  const mins = Math.floor(s / 60);
  const rem = s % 60;
  return `${String(mins).padStart(2, "0")}:${rem.toFixed(1).padStart(4, "0")}`;
}

export function AcousticDeck() {
  const [selectedClip, setSelectedClip] = useState<AudioClipMeta>(AUDIO_CLIPS[0]);
  const [channel, setChannel] = useState<ABChannel>("enhanced");
  const [isPlaying, setIsPlaying] = useState(false);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(selectedClip.durationSec);
  const [peaks, setPeaks] = useState<Float32Array>(() => new Float32Array(160));

  const engineRef = useRef<ABPlaybackEngine | null>(null);
  const waveCanvasRef = useRef<HTMLCanvasElement | null>(null);
  const fftCanvasRef = useRef<HTMLCanvasElement | null>(null);

  useEffect(() => {
    const engine = new ABPlaybackEngine({
      onTimeUpdate: (cur, dur) => {
        setCurrentTime(cur);
        if (dur > 0) setDuration(dur);
      },
      onStateChange: (playing) => setIsPlaying(playing),
      onError: (msg) => setErrorMsg(msg),
    });
    engineRef.current = engine;
    return () => {
      engine.dispose();
      engineRef.current = null;
    };
  }, []);

  useEffect(() => {
    const engine = engineRef.current;
    if (!engine) return;
    let cancelled = false;
    setIsLoading(true);
    setErrorMsg(null);

    engine
      .loadPair(selectedClip.originalUrl, selectedClip.enhancedUrl)
      .then((loadedPeaks) => {
        if (!cancelled) {
          setPeaks(loadedPeaks);
          setIsLoading(false);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setErrorMsg("Audio sample could not be decoded in this browser.");
          setIsLoading(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [selectedClip]);

  const handleChannelSwitch = (next: ABChannel) => {
    setChannel(next);
    engineRef.current?.setChannel(next);
  };

  const handleTogglePlay = () => {
    const engine = engineRef.current;
    if (!engine || isLoading) return;
    if (isPlaying) {
      engine.pause();
    } else {
      void engine.play();
    }
  };

  const handleSeekClick = (e: React.MouseEvent<HTMLCanvasElement>) => {
    const canvas = waveCanvasRef.current;
    const engine = engineRef.current;
    if (!canvas || !engine || duration <= 0) return;
    const rect = canvas.getBoundingClientRect();
    const ratio = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
    engine.seek(ratio * duration);
  };

  const handleSeekKeyDown = (e: React.KeyboardEvent<HTMLCanvasElement>) => {
    const engine = engineRef.current;
    if (!engine || duration <= 0) return;
    if (e.key === "ArrowRight") {
      e.preventDefault();
      engine.seek(Math.min(duration, currentTime + 1));
    } else if (e.key === "ArrowLeft") {
      e.preventDefault();
      engine.seek(Math.max(0, currentTime - 1));
    } else if (e.key === " ") {
      e.preventDefault();
      handleTogglePlay();
    }
  };

  // Draw waveform scrubber
  useEffect(() => {
    const canvas = waveCanvasRef.current;
    if (!canvas) return;
    const dpr = window.devicePixelRatio || 1;
    const width = canvas.clientWidth;
    const height = canvas.clientHeight;
    if (width === 0 || height === 0) return;

    canvas.width = width * dpr;
    canvas.height = height * dpr;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;
    ctx.scale(dpr, dpr);
    ctx.clearRect(0, 0, width, height);

    const progress = duration > 0 ? currentTime / duration : 0;
    const bars = peaks.length;
    const step = width / bars;
    const barWidth = Math.max(2, step * 0.58);
    const activeColor = channel === "enhanced" ? "#0F766E" : "#B45309";
    const playedCutoff = progress * width;

    for (let i = 0; i < bars; i++) {
      const x = i * step;
      const amp = Math.max(0.08, peaks[i] || 0.08);
      const barH = amp * (height * 0.78);
      const y = (height - barH) / 2;

      ctx.fillStyle = x <= playedCutoff ? activeColor : "rgba(17, 18, 22, 0.16)";
      ctx.beginPath();
      ctx.roundRect(x, y, barWidth, barH, 1.5);
      ctx.fill();
    }

    // Playhead hairline
    const headX = Math.min(width - 1, Math.max(1, playedCutoff));
    ctx.fillStyle = "#111216";
    ctx.fillRect(headX - 1, 0, 2, height);
  }, [peaks, currentTime, duration, channel]);

  // Draw live FFT spectrum
  useEffect(() => {
    const canvas = fftCanvasRef.current;
    if (!canvas) return;
    const dpr = window.devicePixelRatio || 1;
    const width = canvas.clientWidth;
    const height = canvas.clientHeight;
    if (width === 0 || height === 0) return;
    canvas.width = width * dpr;
    canvas.height = height * dpr;

    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    const freqBins = new Uint8Array(512);
    let rafId: number | null = null;

    const draw = () => {
      ctx.save();
      ctx.scale(dpr, dpr);
      ctx.clearRect(0, 0, width, height);

      const hasLive = engineRef.current?.getFrequencyData(freqBins) ?? false;
      const barCount = 48;
      const step = width / barCount;
      const barW = Math.max(2, step * 0.6);
      const color = channel === "enhanced" ? "#0F766E" : "#B45309";

      for (let i = 0; i < barCount; i++) {
        const binIdx = Math.floor((i / barCount) * 180);
        const val = hasLive ? freqBins[binIdx] / 255 : 0.04;
        const barH = Math.max(2, val * (height - 4));
        ctx.fillStyle = hasLive ? color : "rgba(17, 18, 22, 0.14)";
        ctx.fillRect(i * step, height - barH, barW, barH);
      }
      ctx.restore();

      if (isPlaying) {
        rafId = requestAnimationFrame(draw);
      }
    };

    draw();
    return () => {
      if (rafId !== null) cancelAnimationFrame(rafId);
    };
  }, [isPlaying, channel]);

  return (
    <section id="demo" className="deck-section">
      <div className="container">
        <div className="section-header" data-scroll-reveal>
          <h2 className="section-title">Sample-aligned A/B acoustic deck.</h2>
          <p className="section-desc">
            Audition real 48 kHz outputs from the Solo-1 inference engine. Switch
            between the raw recording and the enhanced master in real time with
            zero phase drift.
          </p>
        </div>

        <div className="deck-chassis" data-scroll-reveal>
          {/* Top Control Bar */}
          <div className="deck-toolbar">
            <div className="deck-variant-group" role="group" aria-label="Model variant">
              {AUDIO_CLIPS.map((clip) => {
                const active = clip.id === selectedClip.id;
                return (
                  <button
                    key={clip.id}
                    type="button"
                    className={`deck-seg-btn mono ${active ? "is-active" : ""}`}
                    aria-pressed={active}
                    onClick={() => setSelectedClip(clip)}
                  >
                    {clip.label}
                  </button>
                );
              })}
            </div>

            <div className="deck-ab-group" role="group" aria-label="A/B Signal Monitor">
              <button
                type="button"
                className={`deck-ab-btn ${channel === "original" ? "is-original" : ""}`}
                aria-pressed={channel === "original"}
                onClick={() => handleChannelSwitch("original")}
              >
                <span className="deck-dot deck-dot-amber" aria-hidden="true" />
                <span>Original (Raw)</span>
              </button>
              <button
                type="button"
                className={`deck-ab-btn ${channel === "enhanced" ? "is-enhanced" : ""}`}
                aria-pressed={channel === "enhanced"}
                onClick={() => handleChannelSwitch("enhanced")}
              >
                <span className="deck-dot deck-dot-teal" aria-hidden="true" />
                <span>Solo-1 Enhanced</span>
              </button>
            </div>
          </div>

          {/* Transport + Waveform */}
          <div className="deck-stage">
            <button
              type="button"
              className="deck-play-btn"
              onClick={handleTogglePlay}
              disabled={isLoading || Boolean(errorMsg)}
              aria-label={isPlaying ? "Pause audio" : "Play audio"}
            >
              {isPlaying ? <Pause size={20} aria-hidden="true" /> : <Play size={20} aria-hidden="true" />}
            </button>

            <div className="deck-visuals">
              {errorMsg ? (
                <div className="deck-error mono">{errorMsg}</div>
              ) : (
                <>
                  <canvas
                    ref={waveCanvasRef}
                    className="deck-wave-canvas"
                    role="slider"
                    tabIndex={0}
                    aria-label="Audio playback position"
                    aria-valuemin={0}
                    aria-valuemax={Math.round(duration)}
                    aria-valuenow={Math.round(currentTime)}
                    onClick={handleSeekClick}
                    onKeyDown={handleSeekKeyDown}
                  />
                  <div className="deck-fft-row">
                    <span className="deck-fft-label mono">
                      <Volume2 size={13} aria-hidden="true" />
                      <span>LIVE FFT SPECTRUM</span>
                    </span>
                    <canvas ref={fftCanvasRef} className="deck-fft-canvas" aria-hidden="true" />
                    <span className="deck-timecode mono">
                      {formatTime(currentTime)} / {formatTime(duration)}
                    </span>
                  </div>
                </>
              )}
            </div>
          </div>

          {/* Variant Description & Telemetry */}
          <div className="deck-footer">
            <p className="deck-variant-summary">{selectedClip.summary}</p>
            <dl className="deck-telemetry">
              <div className="deck-metric">
                <dt>Sample Rate</dt>
                <dd className="mono">{selectedClip.sampleRateHz.toLocaleString()} Hz</dd>
              </div>
              <div className="deck-metric">
                <dt>Integrated</dt>
                <dd className="mono">{selectedClip.measuredLufs.toFixed(2)} LUFS</dd>
              </div>
              <div className="deck-metric">
                <dt>True Peak</dt>
                <dd className="mono">{selectedClip.truePeakDbfs.toFixed(2)} dBFS</dd>
              </div>
              <div className="deck-metric">
                <dt>Throughput</dt>
                <dd className="mono">{selectedClip.realtimeFactor.toFixed(1)}x RTF</dd>
              </div>
            </dl>
          </div>
        </div>
      </div>
    </section>
  );
}
