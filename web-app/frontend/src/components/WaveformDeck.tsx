import { useEffect, useRef, useState } from "react";
import { Download, Pause, Play, Volume2 } from "lucide-react";
import { SessionRecord } from "../types";

interface WaveformDeckProps {
  session: SessionRecord;
}

function formatTime(sec: number): string {
  if (!Number.isFinite(sec) || sec < 0) return "0:00";
  const m = Math.floor(sec / 60);
  const s = Math.floor(sec % 60);
  return `${m}:${s.toString().padStart(2, "0")}`;
}

export function WaveformDeck({ session }: WaveformDeckProps) {
  const [mode, setMode] = useState<"enhanced" | "original">("enhanced");
  const [isPlaying, setIsPlaying] = useState(false);
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(session.duration_sec);

  const origAudioRef = useRef<HTMLAudioElement | null>(null);
  const enhAudioRef = useRef<HTMLAudioElement | null>(null);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);

  useEffect(() => {
    setIsPlaying(false);
    setCurrentTime(0);
    setDuration(session.duration_sec);
    setMode("enhanced");
    if (origAudioRef.current) {
      origAudioRef.current.pause();
      origAudioRef.current.currentTime = 0;
    }
    if (enhAudioRef.current) {
      enhAudioRef.current.pause();
      enhAudioRef.current.currentTime = 0;
    }
    return () => {
      for (const el of [origAudioRef.current, enhAudioRef.current]) {
        if (el) {
          el.pause();
          el.removeAttribute("src");
          el.load();
        }
      }
    };
  }, [session.id, session.duration_sec]);

  useEffect(() => {
    const activeEl = mode === "enhanced" ? enhAudioRef.current : origAudioRef.current;
    const inactiveEl = mode === "enhanced" ? origAudioRef.current : enhAudioRef.current;
    if (!activeEl || !inactiveEl) return;

    const wasPlaying = !inactiveEl.paused;
    const syncTime = inactiveEl.currentTime;
    inactiveEl.pause();
    activeEl.currentTime = syncTime;
    if (wasPlaying) {
      void activeEl.play();
    }
  }, [mode]);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    const dpr = window.devicePixelRatio || 1;
    const rect = canvas.getBoundingClientRect();
    canvas.width = Math.max(1, Math.floor(rect.width * dpr));
    canvas.height = Math.max(1, Math.floor(rect.height * dpr));
    ctx.scale(dpr, dpr);

    const w = rect.width;
    const h = rect.height;
    ctx.clearRect(0, 0, w, h);

    const peaks = mode === "enhanced" ? session.output_peaks : session.input_peaks;
    const progress = duration > 0 ? Math.min(1, currentTime / duration) : 0;
    const styles = getComputedStyle(document.documentElement);
    const activeColor =
      mode === "enhanced"
        ? styles.getPropertyValue("--md-sys-color-primary").trim()
        : styles.getPropertyValue("--md-sys-color-tertiary").trim();
    const mutedColor = styles.getPropertyValue("--md-sys-color-outline-variant").trim();

    const n = peaks.length || 1;
    const slotW = w / n;
    const barW = Math.max(2, slotW * 0.62);
    const midY = h / 2;

    for (let i = 0; i < n; i++) {
      const amp = Math.max(0.06, peaks[i] ?? 0.06);
      const barH = amp * (h * 0.84);
      const x = i * slotW + (slotW - barW) / 2;
      const y = midY - barH / 2;
      ctx.fillStyle = i / n <= progress ? activeColor : mutedColor;
      ctx.beginPath();
      ctx.roundRect(x, y, barW, barH, barW / 2);
      ctx.fill();
    }
  }, [session, mode, currentTime, duration]);

  const togglePlay = () => {
    const el = mode === "enhanced" ? enhAudioRef.current : origAudioRef.current;
    if (!el) return;
    if (el.paused) {
      void el.play();
      setIsPlaying(true);
    } else {
      el.pause();
      setIsPlaying(false);
    }
  };

  const handleSeek = (e: React.MouseEvent<HTMLCanvasElement>) => {
    const canvas = canvasRef.current;
    const el = mode === "enhanced" ? enhAudioRef.current : origAudioRef.current;
    if (!canvas || !el || duration <= 0) return;
    const rect = canvas.getBoundingClientRect();
    const ratio = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
    const target = ratio * duration;
    el.currentTime = target;
    setCurrentTime(target);
  };

  const handleTimeUpdate = (source: "enhanced" | "original") => {
    if (source !== mode) return;
    const el = source === "enhanced" ? enhAudioRef.current : origAudioRef.current;
    if (!el) return;
    setCurrentTime(el.currentTime);
    if (Number.isFinite(el.duration) && el.duration > 0) {
      setDuration(el.duration);
    }
  };

  return (
    <div style={{ display: "flex", flexDirection: "column", gap: 16 }}>
      <audio
        ref={origAudioRef}
        src={session.originalUrl}
        preload="auto"
        onTimeUpdate={() => handleTimeUpdate("original")}
        onEnded={() => setIsPlaying(false)}
      />
      <audio
        ref={enhAudioRef}
        src={session.enhancedUrl}
        preload="auto"
        onTimeUpdate={() => handleTimeUpdate("enhanced")}
        onEnded={() => setIsPlaying(false)}
      />

      <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12, flexWrap: "wrap" }}>
        <div style={{ display: "flex", alignItems: "center", gap: 12 }}>
          <button
            type="button"
            className="m3-btn m3-btn-filled"
            onClick={togglePlay}
            aria-label={isPlaying ? "Pause audio" : "Play audio"}
            style={{ width: 44, height: 44, padding: 0 }}
          >
            {isPlaying ? <Pause size={18} /> : <Play size={18} style={{ marginLeft: 2 }} />}
          </button>
          <div>
            <div style={{ fontWeight: 700, fontSize: "0.98rem" }}>{session.filename}</div>
            <div className="mono" style={{ fontSize: "0.78rem", color: "var(--md-sys-color-on-surface-variant)" }}>
              {formatTime(currentTime)} / {formatTime(duration)} · 48 kHz · {session.output_channels === 2 ? "Stereo" : "Mono"}
            </div>
          </div>
        </div>

        <div style={{ display: "flex", alignItems: "center", gap: 10 }}>
          <div className="m3-segmented" style={{ width: 220 }} role="group" aria-label="A/B audio comparison">
            <button
              type="button"
              className={mode === "original" ? "selected" : ""}
              onClick={() => setMode("original")}
            >
              Original
            </button>
            <button
              type="button"
              className={mode === "enhanced" ? "selected" : ""}
              onClick={() => setMode("enhanced")}
            >
              Enhanced
            </button>
          </div>

          <a
            className="m3-btn m3-btn-tonal"
            href={`${session.enhancedUrl}?download=true`}
            download
            style={{ textDecoration: "none" }}
          >
            <Download size={16} />
            Export WAV
          </a>
        </div>
      </div>

      <div
        style={{
          backgroundColor: "var(--md-sys-color-surface-container-low)",
          borderRadius: "var(--m3-radius-md)",
          padding: "14px 16px",
        }}
      >
        <canvas
          ref={canvasRef}
          onClick={handleSeek}
          style={{ width: "100%", height: 96, display: "block", cursor: "pointer" }}
          aria-label="Interactive audio waveform"
        />
      </div>

      <div className="telemetry-strip">
        <div className="telemetry-cell">
          <div className="telemetry-cell-label">Loudness (In → Out)</div>
          <div className="telemetry-cell-val mono">
            {session.input_lufs.toFixed(1)} → {session.output_lufs.toFixed(1)} LUFS
          </div>
        </div>
        <div className="telemetry-cell">
          <div className="telemetry-cell-label">True Peak (In → Out)</div>
          <div className="telemetry-cell-val mono">
            {session.input_true_peak_dbfs.toFixed(1)} → {session.output_true_peak_dbfs.toFixed(1)} dBFS
          </div>
        </div>
        <div className="telemetry-cell">
          <div className="telemetry-cell-label">Inference Speed</div>
          <div className="telemetry-cell-val mono">{session.realtime_factor.toFixed(1)}x RT</div>
        </div>
        <div className="telemetry-cell">
          <div className="telemetry-cell-label">Model + Profile</div>
          <div className="telemetry-cell-val" style={{ display: "flex", alignItems: "center", gap: 6, textTransform: "capitalize" }}>
            <Volume2 size={15} />
            {session.variant} · {session.profile}
          </div>
        </div>
      </div>
    </div>
  );
}
