import { useEffect, useState } from "react";

interface VoiceWaveProgressProps {
  filename: string;
  variant: string;
  profile: string;
}

const BAR_HEIGHTS = [
  28, 46, 68, 42, 84, 96, 58, 74, 90, 48, 64, 98, 76, 52, 86, 66, 40, 72,
  94, 60, 44, 80, 92, 56, 70, 88, 50, 66, 82, 46, 62, 74, 38, 54, 42, 30,
];

const STAGES = [
  "Polyphase resampling to 48 kHz",
  "Extracting ERB & Vorbis STFT features",
  "Running Solo-1 stateless TCN inference",
  "Mastering ITU-R BS.1770-4 & 4x true-peak limiter",
];

export function VoiceWaveProgress({ filename, variant, profile }: VoiceWaveProgressProps) {
  const [progress, setProgress] = useState(8);
  const [elapsedSec, setElapsedSec] = useState(0);

  useEffect(() => {
    const start = performance.now();
    const id = window.setInterval(() => {
      const dt = (performance.now() - start) / 1000;
      setElapsedSec(dt);
      // Smooth asymptotic curve from 8% toward 95%
      const pct = 8 + 87 * (1 - Math.exp(-dt * 0.65));
      setProgress(Math.min(95, pct));
    }, 80);
    return () => window.clearInterval(id);
  }, [filename]);

  const stageIndex = Math.min(STAGES.length - 1, Math.floor((progress / 100) * STAGES.length));
  const activeBars = Math.round((progress / 100) * BAR_HEIGHTS.length);

  return (
    <div
      className="voice-wave-card"
      role="progressbar"
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={Math.round(progress)}
      aria-label={`Enhancing ${filename}`}
    >
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 12, flexWrap: "wrap" }}>
        <div>
          <div style={{ fontWeight: 700, fontSize: "0.96rem" }}>
            Enhancing {filename}
          </div>
          <div style={{ fontSize: "0.82rem", color: "var(--md-sys-color-on-primary-container)", opacity: 0.85, marginTop: 2 }}>
            {STAGES[stageIndex]} · <span style={{ textTransform: "capitalize" }}>{variant}</span> / {profile}
          </div>
        </div>
        <div className="mono" style={{ fontSize: "0.86rem", fontWeight: 700 }}>
          {Math.round(progress)}% · {elapsedSec.toFixed(1)}s
        </div>
      </div>

      <div className="voice-wave-track" aria-hidden="true">
        {BAR_HEIGHTS.map((h, idx) => {
          const isActive = idx < activeBars;
          const isHead = idx === activeBars - 1 || idx === activeBars;
          return (
            <span
              key={idx}
              className={`voice-wave-bar ${isActive ? "active" : ""} ${isHead ? "head" : ""}`}
              style={{
                height: `${h}%`,
                animationDelay: `${(idx % 9) * 90}ms`,
              }}
            />
          );
        })}
      </div>
    </div>
  );
}
