import { useEffect, useMemo, useRef, useState } from "react";
import {
  Activity,
  AudioWaveform,
  Download,
  ExternalLink,
  Gauge,
  Layers,
  LayoutDashboard,
  Moon,
  Plus,
  Settings,
  Sliders,
  Sparkles,
  Sun,
  Trash2,
  UploadCloud,
  Volume2,
} from "lucide-react";
import {
  deleteSessionById,
  enhanceAudioFile,
  fetchBrandConfig,
  fetchHealth,
  fetchSessions,
  saveBrandConfig,
  toggleSessionActive,
} from "./api/client";
import { BatchQueueView } from "./components/BatchQueueView";
import { BrandSettingsView } from "./components/BrandSettingsView";
import { HeroGraphic } from "./components/HeroGraphic";
import { MicRecorder } from "./components/MicRecorder";
import { PresetsView } from "./components/PresetsView";
import { VoiceWaveProgress } from "./components/VoiceWaveProgress";
import { WaveformDeck } from "./components/WaveformDeck";
import { applyM3Theme } from "./theme/m3Theme";
import {
  BrandConfig,
  EnhancementParams,
  HealthStatus,
  MasteringProfileType,
  NavSection,
  SessionRecord,
} from "./types";

const INITIAL_BRAND: BrandConfig = {
  brandName: "Solo Studio",
  tagline: "Full-Band Edge Speech Enhancement",
  monogram: "Solo",
  logoUrl: "",
  seedColor: "#4E3FE0",
  themeMode: "light",
  supportUrl: "https://asimovsuperintelligence.ai/docs/solo-1",
  showModelBadge: true,
  modelLabel: "Solo-1 48kHz Engine",
};

const INITIAL_PARAMS: EnhancementParams = {
  variant: "direct",
  profile: "intimate",
  customLufs: -16,
  truePeakDb: -1.0,
  channelMode: "mono",
  balanceChannels: false,
};

function profileTargetLabel(params: EnhancementParams): string {
  switch (params.profile) {
    case "intimate":
      return "-16.0 LUFS";
    case "presence":
      return "-14.0 LUFS";
    case "cinema":
      return "-23.0 LUFS";
    case "custom":
      return `${params.customLufs.toFixed(1)} LUFS`;
    case "disabled":
      return "Bypass";
  }
}

export function App() {
  const [nav, setNav] = useState<NavSection>("studio");
  const [brand, setBrand] = useState<BrandConfig>(INITIAL_BRAND);
  const [health, setHealth] = useState<HealthStatus | null>(null);
  const [sessions, setSessions] = useState<SessionRecord[]>([]);
  const [activeSessionId, setActiveSessionId] = useState<string | null>(null);

  const [params, setParams] = useState<EnhancementParams>(INITIAL_PARAMS);
  const [pendingFile, setPendingFile] = useState<File | null>(null);
  const [dragging, setDragging] = useState(false);
  const [processing, setProcessing] = useState(false);
  const [processingName, setProcessingName] = useState<string>("");
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const fileInputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    applyM3Theme(brand.seedColor, brand.themeMode);
    document.title = `${brand.brandName} — ${brand.tagline}`;
  }, [brand]);

  useEffect(() => {
    void (async () => {
      try {
        const [b, h, s] = await Promise.all([fetchBrandConfig(), fetchHealth(), fetchSessions()]);
        setBrand(b);
        setHealth(h);
        setSessions(s);
        if (s.length > 0) setActiveSessionId(s[0].id);
      } catch (err) {
        setErrorMsg(err instanceof Error ? err.message : "Backend API unreachable");
      }
    })();
  }, []);

  const activeSession = useMemo(
    () => sessions.find((s) => s.id === activeSessionId) ?? sessions[0] ?? null,
    [sessions, activeSessionId]
  );

  const avgRealtime = useMemo(() => {
    if (sessions.length === 0) return "—";
    const sum = sessions.reduce((acc, s) => acc + s.realtime_factor, 0);
    return `${(sum / sessions.length).toFixed(1)}x`;
  }, [sessions]);

  const formattedDate = useMemo(
    () =>
      new Intl.DateTimeFormat("en-US", {
        weekday: "long",
        day: "2-digit",
        month: "long",
        year: "numeric",
      }).format(new Date()),
    []
  );

  const handleRunEnhancement = async (fileOverride?: File) => {
    const targetFile = fileOverride ?? pendingFile;
    if (!targetFile) return;
    setProcessing(true);
    setProcessingName(targetFile.name);
    setErrorMsg(null);
    try {
      const created = await enhanceAudioFile(targetFile, params);
      setSessions((prev) => [created, ...prev]);
      setActiveSessionId(created.id);
      setPendingFile(null);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Enhancement failed");
    } finally {
      setProcessing(false);
      setProcessingName("");
    }
  };

  const handleFileChosen = (file: File | undefined) => {
    if (!file) return;
    setPendingFile(file);
    setErrorMsg(null);
    setNav("studio");
  };

  const handleToggleSession = async (id: string) => {
    try {
      const updated = await toggleSessionActive(id);
      setSessions((prev) => prev.map((s) => (s.id === id ? updated : s)));
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Failed to update session");
    }
  };

  const handleDeleteSession = async (id: string) => {
    // Unmount/release audio streams before issuing DELETE on Windows
    const previousSessions = sessions;
    const filtered = sessions.filter((s) => s.id !== id);
    setSessions(filtered);
    if (activeSessionId === id) {
      setActiveSessionId(filtered[0]?.id ?? null);
    }
    try {
      await deleteSessionById(id);
    } catch (err) {
      setSessions(previousSessions);
      setErrorMsg(err instanceof Error ? err.message : "Failed to delete session");
    }
  };

  const handleQuickThemeToggle = async () => {
    const next: BrandConfig = { ...brand, themeMode: brand.themeMode === "light" ? "dark" : "light" };
    setBrand(next);
    try {
      await saveBrandConfig(next);
    } catch {
      // keep local preview if offline
    }
  };

  const navItems: { id: NavSection; label: string; icon: typeof LayoutDashboard }[] = [
    { id: "studio", label: "Studio", icon: LayoutDashboard },
    { id: "presets", label: "Presets", icon: Sliders },
    { id: "batch", label: "Batch Queue", icon: Layers },
    { id: "settings", label: "Brand Settings", icon: Settings },
  ];

  const pageTitles: Record<NavSection, string> = {
    studio: "Audio Studio",
    presets: "Models & Mastering",
    batch: "Batch Queue",
    settings: "Brand & White-Label",
  };

  return (
    <div className="app-shell">
      <aside className="nav-drawer" aria-label="Primary navigation">
        <div className="brand-header">
          <div className="brand-mark" aria-hidden="true">
            {brand.logoUrl ? <img src={brand.logoUrl} alt="" /> : brand.monogram}
          </div>
          <div style={{ minWidth: 0 }}>
            <div className="brand-title">{brand.brandName}</div>
            <div className="brand-subtitle">{brand.tagline}</div>
          </div>
        </div>

        <button
          type="button"
          className="m3-fab-extended"
          onClick={() => {
            setNav("studio");
            fileInputRef.current?.click();
          }}
        >
          <span>New Enhancement</span>
          <span className="m3-fab-icon-badge" aria-hidden="true">
            <Plus size={18} />
          </span>
        </button>

        <nav className="nav-list">
          {navItems.map((item) => {
            const Icon = item.icon;
            return (
              <button
                key={item.id}
                type="button"
                className={`nav-item ${nav === item.id ? "active" : ""}`}
                onClick={() => setNav(item.id)}
              >
                <Icon size={18} />
                <span>{item.label}</span>
              </button>
            );
          })}
        </nav>

        {brand.showModelBadge && (
          <div className="nav-footer-card">
            <div className="nav-footer-status">
              <span className={`status-dot ${health?.status === "ready" ? "" : "warn"}`} />
              <span>{health?.status === "ready" ? "Engine Ready" : "Checking Engine"}</span>
            </div>
            <div style={{ fontSize: "0.78rem", color: "var(--md-sys-color-on-surface-variant)" }}>
              {brand.modelLabel} · {health ? `${health.sampleRate / 1000} kHz Full-Band` : "Local ONNX"}
            </div>
            {brand.supportUrl && (
              <a
                href={brand.supportUrl}
                target="_blank"
                rel="noreferrer"
                className="m3-btn m3-btn-tonal"
                style={{ padding: "8px 12px", fontSize: "0.8rem", textDecoration: "none" }}
              >
                Documentation
                <ExternalLink size={13} />
              </a>
            )}
          </div>
        )}
      </aside>

      <main className="main-content">
        <header className="top-bar">
          <div>
            <h1 className="page-heading">{pageTitles[nav]}</h1>
            <div className="page-date">{formattedDate}</div>
          </div>

          <div className="top-actions">
            <button
              type="button"
              className="m3-icon-btn"
              onClick={handleQuickThemeToggle}
              aria-label={`Switch to ${brand.themeMode === "light" ? "dark" : "light"} mode`}
              title="Toggle Light / Dark Surface"
            >
              {brand.themeMode === "light" ? <Moon size={18} /> : <Sun size={18} />}
            </button>

            <div className="m3-profile-pill">
              <span className="m3-avatar-badge">{brand.monogram}</span>
              <span>{brand.brandName}</span>
            </div>
          </div>
        </header>

        <input
          ref={fileInputRef}
          type="file"
          accept="audio/*"
          hidden
          onChange={(e) => handleFileChosen(e.target.files?.[0])}
        />

        {errorMsg && (
          <div
            role="alert"
            style={{
              padding: "14px 18px",
              borderRadius: "var(--m3-radius-md)",
              backgroundColor: "var(--md-sys-color-error-container)",
              color: "var(--md-sys-color-on-error-container)",
              fontWeight: 600,
              fontSize: "0.9rem",
            }}
          >
            {errorMsg}
          </div>
        )}

        {nav === "studio" && (
          <>
            <section className="hero-banner" aria-label="Studio workspace header">
              <div>
                <h2 className="hero-title">Studio-clean speech, processed locally.</h2>
                <p className="hero-sub">
                  Isolate voice, suppress room reverb, and master to ITU-R BS.1770-4 loudness targets at 48 kHz with zero cloud upload.
                </p>
                <div className="hero-cta-row">
                  <button
                    type="button"
                    className="m3-btn m3-btn-filled"
                    onClick={() => fileInputRef.current?.click()}
                  >
                    <UploadCloud size={17} />
                    Upload Audio
                  </button>
                  <MicRecorder
                    disabled={processing}
                    onRecorded={(file) => {
                      setPendingFile(file);
                      void handleRunEnhancement(file);
                    }}
                  />
                </div>
              </div>
              <HeroGraphic />
            </section>

            <section aria-label="Studio telemetry overview">
              <h2 className="section-label">Overview</h2>
              <div className="overview-grid">
                <div className="overview-tile amber">
                  <div className="tile-icon-ring">
                    <Gauge size={22} />
                  </div>
                  <div>
                    <div className="tile-value mono">{avgRealtime}</div>
                    <div className="tile-caption">Avg Inference Speed</div>
                  </div>
                </div>

                <div className="overview-tile primary">
                  <div className="tile-icon-ring">
                    <Volume2 size={22} />
                  </div>
                  <div>
                    <div className="tile-value mono">{profileTargetLabel(params)}</div>
                    <div className="tile-caption">Target Loudness</div>
                  </div>
                </div>

                <div className="overview-tile coral">
                  <div className="tile-icon-ring">
                    <Activity size={22} />
                  </div>
                  <div>
                    <div className="tile-value mono">{params.truePeakDb.toFixed(1)} dBFS</div>
                    <div className="tile-caption">True-Peak Ceiling</div>
                  </div>
                </div>

                <div className="overview-tile lavender">
                  <div className="tile-icon-ring">
                    <AudioWaveform size={22} />
                  </div>
                  <div>
                    <div className="tile-value mono">{sessions.length}</div>
                    <div className="tile-caption">Processed Sessions</div>
                  </div>
                </div>
              </div>
            </section>

            <section className="workbench-grid" aria-label="Enhancement workbench">
              <div className="m3-card" style={{ display: "flex", flexDirection: "column", gap: 20 }}>
                <div
                  className={`dropzone ${dragging ? "dragging" : ""}`}
                  onDragOver={(e) => {
                    e.preventDefault();
                    setDragging(true);
                  }}
                  onDragLeave={() => setDragging(false)}
                  onDrop={(e) => {
                    e.preventDefault();
                    setDragging(false);
                    handleFileChosen(e.dataTransfer.files?.[0]);
                  }}
                  onClick={() => fileInputRef.current?.click()}
                  role="button"
                  tabIndex={0}
                  onKeyDown={(e) => e.key === "Enter" && fileInputRef.current?.click()}
                >
                  <UploadCloud size={26} style={{ marginBottom: 6, opacity: 0.85 }} />
                  <div style={{ fontWeight: 700, fontSize: "0.98rem" }}>
                    {pendingFile ? pendingFile.name : "Drop WAV, FLAC, OGG, MP3, or WebM here"}
                  </div>
                  <div style={{ fontSize: "0.82rem", opacity: 0.78, marginTop: 4 }}>
                    {pendingFile
                      ? `${(pendingFile.size / 1024 / 1024).toFixed(2)} MB ready for 48 kHz processing`
                      : "Click to browse or drag a recording from your computer"}
                  </div>
                </div>

                {processing && (
                  <VoiceWaveProgress
                    filename={processingName || pendingFile?.name || "audio"}
                    variant={params.variant}
                    profile={params.profile}
                  />
                )}

                {activeSession ? (
                  <WaveformDeck session={activeSession} />
                ) : (
                  <div
                    style={{
                      padding: "24px 16px",
                      borderRadius: "var(--m3-radius-md)",
                      backgroundColor: "var(--md-sys-color-surface-container-low)",
                      textAlign: "center",
                      color: "var(--md-sys-color-on-surface-variant)",
                      fontSize: "0.9rem",
                    }}
                  >
                    Upload or record an audio clip and run enhancement to inspect A/B waveforms and LUFS telemetry.
                  </div>
                )}
              </div>

              <div className="m3-card" style={{ display: "flex", flexDirection: "column", gap: 18 }}>
                <h2 style={{ margin: 0, fontSize: "1.08rem", fontWeight: 700 }}>Processing Chain</h2>

                <div className="form-field">
                  <span className="form-label">Acoustic Model Variant</span>
                  <div className="m3-segmented" role="group" aria-label="Model variant">
                    <button
                      type="button"
                      className={params.variant === "direct" ? "selected" : ""}
                      onClick={() => setParams((p) => ({ ...p, variant: "direct" }))}
                    >
                      Direct (Clean)
                    </button>
                    <button
                      type="button"
                      className={params.variant === "organic" ? "selected" : ""}
                      onClick={() => setParams((p) => ({ ...p, variant: "organic" }))}
                    >
                      Organic (Air)
                    </button>
                  </div>
                </div>

                <div className="form-field">
                  <span className="form-label">Mastering Profile (ITU-R BS.1770-4)</span>
                  <div className="chip-row">
                    {(
                      [
                        { id: "intimate", label: "Intimate -16" },
                        { id: "presence", label: "Presence -14" },
                        { id: "cinema", label: "Cinema -23" },
                        { id: "custom", label: "Custom" },
                        { id: "disabled", label: "Bypass" },
                      ] as { id: MasteringProfileType; label: string }[]
                    ).map((prof) => (
                      <button
                        key={prof.id}
                        type="button"
                        className={`m3-chip ${params.profile === prof.id ? "selected" : ""}`}
                        onClick={() => setParams((p) => ({ ...p, profile: prof.id }))}
                      >
                        {prof.label}
                      </button>
                    ))}
                  </div>
                </div>

                {params.profile === "custom" && (
                  <div className="form-field">
                    <div style={{ display: "flex", justifyContent: "space-between" }}>
                      <label className="form-label" htmlFor="custom-lufs-slider">Custom Target Loudness</label>
                      <span className="mono" style={{ fontSize: "0.82rem", fontWeight: 700 }}>
                        {params.customLufs.toFixed(1)} LUFS
                      </span>
                    </div>
                    <input
                      id="custom-lufs-slider"
                      type="range"
                      min={-30}
                      max={-8}
                      step={0.5}
                      value={params.customLufs}
                      onChange={(e) => setParams((p) => ({ ...p, customLufs: Number(e.target.value) }))}
                      className="m3-slider"
                    />
                  </div>
                )}

                {params.profile !== "disabled" && (
                  <div className="form-field">
                    <div style={{ display: "flex", justifyContent: "space-between" }}>
                      <label className="form-label" htmlFor="tp-slider">True-Peak Ceiling</label>
                      <span className="mono" style={{ fontSize: "0.82rem", fontWeight: 700 }}>
                        {params.truePeakDb.toFixed(1)} dBFS
                      </span>
                    </div>
                    <input
                      id="tp-slider"
                      type="range"
                      min={-3.0}
                      max={-0.1}
                      step={0.1}
                      value={params.truePeakDb}
                      onChange={(e) => setParams((p) => ({ ...p, truePeakDb: Number(e.target.value) }))}
                      className="m3-slider"
                    />
                  </div>
                )}

                <div className="form-field">
                  <span className="form-label">Channel Handling</span>
                  <div className="m3-segmented" role="group" aria-label="Channel mode">
                    <button
                      type="button"
                      className={params.channelMode === "mono" ? "selected" : ""}
                      onClick={() => setParams((p) => ({ ...p, channelMode: "mono" }))}
                    >
                      Mono Sum
                    </button>
                    <button
                      type="button"
                      className={params.channelMode === "preserve" ? "selected" : ""}
                      onClick={() => setParams((p) => ({ ...p, channelMode: "preserve" }))}
                    >
                      Preserve Stereo
                    </button>
                  </div>
                </div>

                {params.channelMode === "preserve" && (
                  <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between" }}>
                    <span className="form-label" style={{ margin: 0 }}>Balance L/R Channel LUFS</span>
                    <button
                      type="button"
                      role="switch"
                      aria-checked={params.balanceChannels}
                      className="m3-switch"
                      onClick={() => setParams((p) => ({ ...p, balanceChannels: !p.balanceChannels }))}
                    >
                      <span className="m3-switch-thumb" />
                    </button>
                  </div>
                )}

                <button
                  type="button"
                  className="m3-btn m3-btn-filled"
                  disabled={!pendingFile || processing}
                  onClick={() => void handleRunEnhancement()}
                  style={{ width: "100%", padding: "13px 20px", marginTop: 4 }}
                >
                  <Sparkles size={17} />
                  {processing ? "Enhancing 48 kHz Audio..." : pendingFile ? "Run Solo-1 Enhancement" : "Select Audio File First"}
                </button>
              </div>
            </section>

            <section aria-label="Recent enhanced sessions">
              <h2 className="section-label">Recent Sessions</h2>
              {sessions.length === 0 ? (
                <div className="m3-card" style={{ textAlign: "center", color: "var(--md-sys-color-on-surface-variant)", fontSize: "0.9rem" }}>
                  No processed sessions yet. Upload or record a clip above to create your first mastered WAV.
                </div>
              ) : (
                <div className="session-list">
                  {sessions.map((s) => (
                    <div
                      key={s.id}
                      className={`session-row ${activeSession?.id === s.id ? "selected-row" : ""}`}
                      onClick={() => setActiveSessionId(s.id)}
                      style={{ cursor: "pointer" }}
                    >
                      <div className={`session-thumb ${s.variant}`}>{s.variant}</div>
                      <div style={{ minWidth: 0 }}>
                        <div style={{ fontWeight: 700, fontSize: "0.98rem", overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                          {s.filename}
                        </div>
                        <div style={{ fontSize: "0.84rem", color: "var(--md-sys-color-on-surface-variant)", marginTop: 3 }}>
                          {s.profile.toUpperCase()} · {s.channel_mode === "preserve" ? "Stereo" : "Mono"} ·{" "}
                          <span className="mono">
                            {s.duration_sec.toFixed(1)}s · {s.output_lufs.toFixed(1)} LUFS · {s.realtime_factor.toFixed(1)}x RT
                          </span>
                        </div>
                      </div>

                      <div className="session-actions" onClick={(e) => e.stopPropagation()}>
                        <span style={{ fontSize: "0.8rem", fontWeight: 600, color: "var(--md-sys-color-on-surface-variant)" }}>
                          {s.active ? "Active" : "Archived"}
                        </span>
                        <button
                          type="button"
                          role="switch"
                          aria-checked={s.active}
                          aria-label={`Toggle active state for ${s.filename}`}
                          className="m3-switch"
                          onClick={() => void handleToggleSession(s.id)}
                        >
                          <span className="m3-switch-thumb" />
                        </button>
                        <a
                          className="m3-icon-btn"
                          href={`${s.enhancedUrl}?download=true`}
                          download
                          aria-label={`Download enhanced ${s.filename}`}
                          title="Download Master WAV"
                        >
                          <Download size={16} />
                        </a>
                        <button
                          type="button"
                          className="m3-icon-btn"
                          aria-label={`Delete ${s.filename}`}
                          title="Delete session"
                          onClick={() => void handleDeleteSession(s.id)}
                        >
                          <Trash2 size={16} />
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </section>
          </>
        )}

        {nav === "presets" && (
          <PresetsView
            params={params}
            onApply={(patch) => setParams((prev) => ({ ...prev, ...patch }))}
            onOpenStudio={() => setNav("studio")}
          />
        )}

        {nav === "batch" && (
          <BatchQueueView
            params={params}
            onSessionCreated={(created) => {
              setSessions((prev) => [created, ...prev]);
              setActiveSessionId(created.id);
            }}
          />
        )}

        {nav === "settings" && (
          <BrandSettingsView
            brand={brand}
            onPreview={(next) => setBrand(next)}
            onSave={async (next) => {
              const saved = await saveBrandConfig(next);
              setBrand(saved);
            }}
          />
        )}
      </main>
    </div>
  );
}
export default App;
