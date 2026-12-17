import { CheckCircle2 } from "lucide-react";
import { EnhancementParams, MasteringProfileType, VariantType } from "../types";

interface PresetsViewProps {
  params: EnhancementParams;
  onApply: (patch: Partial<EnhancementParams>) => void;
  onOpenStudio: () => void;
}

const VARIANTS: { id: VariantType; name: string; summary: string; useCase: string }[] = [
  {
    id: "direct",
    name: "Solo-1 Direct",
    summary: "Maximum vocal isolation. Strips fan hum, keyboard transients, HVAC noise, and harsh room echo.",
    useCase: "Podcasts, voiceovers, remote calls, noisy rooms",
  },
  {
    id: "organic",
    name: "Solo-1 Organic",
    summary: "Preserves natural room air, subtle breath detail, and acoustic warmth while removing distracting noise.",
    useCase: "Narrative dialogue, acoustic spaces, documentary",
  },
];

const MASTERING_PROFILES: { id: MasteringProfileType; title: string; lufs: string; desc: string }[] = [
  {
    id: "intimate",
    title: "Intimate",
    lufs: "-16.0 LUFS",
    desc: "Close-mic spoken word, podcasts, and narrative voice with balanced headroom (-1.0 dBFS true-peak).",
  },
  {
    id: "presence",
    title: "Presence",
    lufs: "-14.0 LUFS",
    desc: "High-presence digital streaming target for YouTube, social video, and bright mobile playback.",
  },
  {
    id: "cinema",
    title: "Cinema",
    lufs: "-23.0 LUFS",
    desc: "Broadcast & film dialogue standard (EBU R128) preserving wide dynamic range.",
  },
];

export function PresetsView({ params, onApply, onOpenStudio }: PresetsViewProps) {
  return (
    <div style={{ display: "flex", flexDirection: "column", gap: 24 }}>
      <div className="m3-card">
        <h2 style={{ margin: "0 0 6px", fontSize: "1.2rem", fontWeight: 700 }}>Acoustic Model Variants</h2>
        <p style={{ margin: "0 0 18px", fontSize: "0.88rem", color: "var(--md-sys-color-on-surface-variant)" }}>
          Select which 48 kHz stateless TCN weight profile powers your studio sessions.
        </p>

        <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(280px, 1fr))", gap: 16 }}>
          {VARIANTS.map((v) => {
            const selected = params.variant === v.id;
            return (
              <div
                key={v.id}
                style={{
                  borderRadius: "var(--m3-radius-lg)",
                  padding: 20,
                  border: selected ? "2px solid var(--md-sys-color-primary)" : "1px solid var(--md-sys-color-outline-variant)",
                  backgroundColor: selected ? "var(--md-sys-color-primary-container)" : "var(--md-sys-color-surface-container-low)",
                  color: selected ? "var(--md-sys-color-on-primary-container)" : "var(--md-sys-color-on-surface)",
                  display: "flex",
                  flexDirection: "column",
                  gap: 10,
                }}
              >
                <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
                  <strong style={{ fontSize: "1.05rem" }}>{v.name}</strong>
                  {selected && <CheckCircle2 size={18} />}
                </div>
                <p style={{ margin: 0, fontSize: "0.88rem", opacity: 0.9 }}>{v.summary}</p>
                <div style={{ fontSize: "0.8rem", fontWeight: 600, opacity: 0.8 }}>Best for: {v.useCase}</div>
                <div style={{ marginTop: "auto", paddingTop: 6 }}>
                  <button
                    type="button"
                    className={selected ? "m3-btn m3-btn-filled" : "m3-btn m3-btn-tonal"}
                    onClick={() => {
                      onApply({ variant: v.id });
                      onOpenStudio();
                    }}
                  >
                    {selected ? "Active in Studio" : "Use Variant"}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </div>

      <div className="m3-card">
        <h2 style={{ margin: "0 0 6px", fontSize: "1.2rem", fontWeight: 700 }}>ITU-R BS.1770-4 Mastering Profiles</h2>
        <p style={{ margin: "0 0 18px", fontSize: "0.88rem", color: "var(--md-sys-color-on-surface-variant)" }}>
          Integrated K-weighted loudness normalization paired with a 4x-oversampled true-peak ceiling limiter.
        </p>

        <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(240px, 1fr))", gap: 16 }}>
          {MASTERING_PROFILES.map((p) => {
            const selected = params.profile === p.id;
            return (
              <div
                key={p.id}
                style={{
                  borderRadius: "var(--m3-radius-lg)",
                  padding: 20,
                  border: selected ? "2px solid var(--md-sys-color-primary)" : "1px solid var(--md-sys-color-outline-variant)",
                  backgroundColor: "var(--md-sys-color-surface-container-low)",
                  display: "flex",
                  flexDirection: "column",
                  gap: 8,
                }}
              >
                <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
                  <strong style={{ fontSize: "1.02rem" }}>{p.title}</strong>
                  <span
                    className="mono"
                    style={{
                      fontSize: "0.78rem",
                      fontWeight: 700,
                      padding: "4px 10px",
                      borderRadius: 999,
                      backgroundColor: "var(--md-sys-color-secondary-container)",
                      color: "var(--md-sys-color-on-secondary-container)",
                    }}
                  >
                    {p.lufs}
                  </span>
                </div>
                <p style={{ margin: 0, fontSize: "0.86rem", color: "var(--md-sys-color-on-surface-variant)" }}>{p.desc}</p>
                <div style={{ marginTop: "auto", paddingTop: 8 }}>
                  <button
                    type="button"
                    className={selected ? "m3-btn m3-btn-filled" : "m3-btn m3-btn-outlined"}
                    onClick={() => {
                      onApply({ profile: p.id });
                      onOpenStudio();
                    }}
                  >
                    {selected ? "Selected" : "Apply Profile"}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}
