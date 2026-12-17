import { useEffect, useRef, useState } from "react";
import { Mic, Square } from "lucide-react";

interface MicRecorderProps {
  onRecorded: (file: File) => void;
  disabled?: boolean;
}

export function MicRecorder({ onRecorded, disabled }: MicRecorderProps) {
  const [recording, setRecording] = useState(false);
  const [elapsed, setElapsed] = useState(0);
  const [level, setLevel] = useState(0);
  const [error, setError] = useState<string | null>(null);

  const recorderRef = useRef<MediaRecorder | null>(null);
  const chunksRef = useRef<Blob[]>([]);
  const streamRef = useRef<MediaStream | null>(null);
  const rafRef = useRef<number | null>(null);
  const timerRef = useRef<number | null>(null);
  const audioCtxRef = useRef<AudioContext | null>(null);

  const cleanup = () => {
    if (rafRef.current) cancelAnimationFrame(rafRef.current);
    if (timerRef.current) window.clearInterval(timerRef.current);
    streamRef.current?.getTracks().forEach((t) => t.stop());
    void audioCtxRef.current?.close();
    rafRef.current = null;
    timerRef.current = null;
    streamRef.current = null;
    audioCtxRef.current = null;
    setLevel(0);
  };

  useEffect(() => cleanup, []);

  const startRecording = async () => {
    setError(null);
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      streamRef.current = stream;

      const ctx = new AudioContext();
      audioCtxRef.current = ctx;
      const source = ctx.createMediaStreamSource(stream);
      const analyser = ctx.createAnalyser();
      analyser.fftSize = 256;
      source.connect(analyser);
      const data = new Uint8Array(analyser.frequencyBinCount);

      const updateMeter = () => {
        analyser.getByteTimeDomainData(data);
        let sum = 0;
        for (let i = 0; i < data.length; i++) {
          const v = (data[i] - 128) / 128;
          sum += v * v;
        }
        const rms = Math.sqrt(sum / data.length);
        setLevel(Math.min(1, rms * 3.5));
        rafRef.current = requestAnimationFrame(updateMeter);
      };
      rafRef.current = requestAnimationFrame(updateMeter);

      const mimeType = MediaRecorder.isTypeSupported("audio/webm;codecs=opus")
        ? "audio/webm;codecs=opus"
        : "audio/webm";
      const rec = new MediaRecorder(stream, { mimeType });
      chunksRef.current = [];
      rec.ondataavailable = (e) => {
        if (e.data.size > 0) chunksRef.current.push(e.data);
      };
      rec.onstop = () => {
        const blob = new Blob(chunksRef.current, { type: mimeType });
        const stamp = new Date().toISOString().replace(/[:.]/g, "-").slice(0, 19);
        const file = new File([blob], `mic-take-${stamp}.webm`, { type: mimeType });
        cleanup();
        onRecorded(file);
      };

      rec.start();
      recorderRef.current = rec;
      setElapsed(0);
      setRecording(true);
      timerRef.current = window.setInterval(() => {
        setElapsed((prev) => prev + 1);
      }, 1000);
    } catch (err) {
      cleanup();
      setError(err instanceof Error ? err.message : "Microphone access denied");
    }
  };

  const stopRecording = () => {
    if (recorderRef.current && recorderRef.current.state !== "inactive") {
      recorderRef.current.stop();
    }
    setRecording(false);
  };

  return (
    <div style={{ display: "flex", flexDirection: "column", gap: 8 }}>
      <div style={{ display: "flex", alignItems: "center", gap: 10 }}>
        {!recording ? (
          <button
            type="button"
            className="m3-btn m3-btn-tonal"
            onClick={startRecording}
            disabled={disabled}
          >
            <Mic size={16} />
            Record Mic
          </button>
        ) : (
          <button
            type="button"
            className="m3-btn m3-btn-danger"
            onClick={stopRecording}
          >
            <Square size={15} />
            Stop ({elapsed}s)
          </button>
        )}
        {recording && (
          <div
            style={{
              width: 96,
              height: 8,
              borderRadius: 999,
              backgroundColor: "var(--md-sys-color-surface-container-highest)",
              overflow: "hidden",
            }}
            aria-label="Microphone input level"
          >
            <div
              style={{
                width: `${Math.round(level * 100)}%`,
                height: "100%",
                backgroundColor: "var(--md-sys-color-error)",
                transition: "width 60ms linear",
              }}
            />
          </div>
        )}
      </div>
      {error && (
        <span style={{ fontSize: "0.78rem", color: "var(--md-sys-color-error)" }}>
          {error}
        </span>
      )}
    </div>
  );
}
