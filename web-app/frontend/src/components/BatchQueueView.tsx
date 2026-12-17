import { useRef, useState } from "react";
import { Download, Play, Trash2, UploadCloud } from "lucide-react";
import { enhanceAudioFile } from "../api/client";
import { BatchItem, EnhancementParams, SessionRecord } from "../types";
import { VoiceWaveProgress } from "./VoiceWaveProgress";

interface BatchQueueViewProps {
  params: EnhancementParams;
  onSessionCreated: (session: SessionRecord) => void;
}

export function BatchQueueView({ params, onSessionCreated }: BatchQueueViewProps) {
  const [items, setItems] = useState<BatchItem[]>([]);
  const [running, setRunning] = useState(false);
  const inputRef = useRef<HTMLInputElement | null>(null);

  const addFiles = (files: FileList | null) => {
    if (!files) return;
    const next: BatchItem[] = Array.from(files).map((file, idx) => ({
      localId: `${Date.now()}-${idx}-${file.name}`,
      file,
      status: "queued",
    }));
    setItems((prev) => [...prev, ...next]);
  };

  const runQueue = async () => {
    if (running) return;
    setRunning(true);
    for (const item of items) {
      if (item.status === "done") continue;
      setItems((prev) =>
        prev.map((x) => (x.localId === item.localId ? { ...x, status: "processing", error: undefined } : x))
      );
      try {
        const session = await enhanceAudioFile(item.file, params);
        onSessionCreated(session);
        setItems((prev) =>
          prev.map((x) => (x.localId === item.localId ? { ...x, status: "done", session } : x))
        );
      } catch (err) {
        setItems((prev) =>
          prev.map((x) =>
            x.localId === item.localId
              ? { ...x, status: "error", error: err instanceof Error ? err.message : "Failed" }
              : x
          )
        );
      }
    }
    setRunning(false);
  };

  const queuedCount = items.filter((i) => i.status === "queued" || i.status === "error").length;

  return (
    <div className="m3-card" style={{ display: "flex", flexDirection: "column", gap: 20 }}>
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: 12 }}>
        <div>
          <h2 style={{ margin: 0, fontSize: "1.25rem", fontWeight: 700 }}>Batch Enhancement Queue</h2>
          <p style={{ margin: "4px 0 0", fontSize: "0.88rem", color: "var(--md-sys-color-on-surface-variant)" }}>
            Process multiple recordings sequentially using active settings:{" "}
            <strong style={{ textTransform: "capitalize" }}>{params.variant}</strong> ·{" "}
            <strong style={{ textTransform: "capitalize" }}>{params.profile}</strong> ·{" "}
            <strong style={{ textTransform: "capitalize" }}>{params.channelMode}</strong>.
          </p>
        </div>

        <div style={{ display: "flex", gap: 10 }}>
          <input
            ref={inputRef}
            type="file"
            accept="audio/*"
            multiple
            hidden
            onChange={(e) => addFiles(e.target.files)}
          />
          <button type="button" className="m3-btn m3-btn-tonal" onClick={() => inputRef.current?.click()} disabled={running}>
            <UploadCloud size={16} />
            Add Audio Files
          </button>
          <button
            type="button"
            className="m3-btn m3-btn-filled"
            onClick={runQueue}
            disabled={running || queuedCount === 0}
          >
            <Play size={16} />
            {running ? "Processing..." : `Process Queue (${queuedCount})`}
          </button>
        </div>
      </div>

      {items.some((i) => i.status === "processing") && (
        <VoiceWaveProgress
          filename={items.find((i) => i.status === "processing")?.file.name ?? "audio"}
          variant={params.variant}
          profile={params.profile}
        />
      )}

      {items.length === 0 ? (
        <div
          className="dropzone"
          onClick={() => inputRef.current?.click()}
          role="button"
          tabIndex={0}
          onKeyDown={(e) => e.key === "Enter" && inputRef.current?.click()}
        >
          <UploadCloud size={28} style={{ marginBottom: 8, opacity: 0.75 }} />
          <div style={{ fontWeight: 700 }}>Select multiple WAV, FLAC, OGG, MP3, or WebM files</div>
          <div style={{ fontSize: "0.84rem", color: "var(--md-sys-color-on-surface-variant)", marginTop: 4 }}>
            Each file runs through the 48 kHz Solo-1 ONNX pipeline and ITU-R BS.1770-4 limiter.
          </div>
        </div>
      ) : (
        <div className="session-list">
          {items.map((item) => (
            <div key={item.localId} className="session-row" style={{ gridTemplateColumns: "minmax(0, 1fr) auto" }}>
              <div>
                <div style={{ fontWeight: 700 }}>{item.file.name}</div>
                <div className="mono" style={{ fontSize: "0.78rem", color: "var(--md-sys-color-on-surface-variant)", marginTop: 2 }}>
                  {(item.file.size / 1024 / 1024).toFixed(2)} MB · Status: {item.status.toUpperCase()}
                  {item.session && ` · Out: ${item.session.output_lufs.toFixed(1)} LUFS · ${item.session.realtime_factor.toFixed(1)}x RT`}
                  {item.error && ` · ${item.error}`}
                </div>
              </div>
              <div className="session-actions">
                {item.session && (
                  <a
                    className="m3-btn m3-btn-tonal"
                    href={`${item.session.enhancedUrl}?download=true`}
                    download
                    style={{ textDecoration: "none", padding: "8px 14px" }}
                  >
                    <Download size={15} />
                    WAV
                  </a>
                )}
                <button
                  type="button"
                  className="m3-icon-btn"
                  aria-label="Remove from queue"
                  disabled={item.status === "processing"}
                  onClick={() => setItems((prev) => prev.filter((x) => x.localId !== item.localId))}
                >
                  <Trash2 size={16} />
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
