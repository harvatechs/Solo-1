import { useState } from "react";
import { Check, Download, RotateCcw, Sun, Moon } from "lucide-react";
import { CURATED_SEED_COLORS } from "../theme/m3Theme";
import { BrandConfig } from "../types";

interface BrandSettingsViewProps {
  brand: BrandConfig;
  onPreview: (next: BrandConfig) => void;
  onSave: (next: BrandConfig) => Promise<void>;
}

const DEFAULT_BRAND: BrandConfig = {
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

export function BrandSettingsView({ brand, onPreview, onSave }: BrandSettingsViewProps) {
  const [draft, setDraft] = useState<BrandConfig>(brand);
  const [saving, setSaving] = useState(false);
  const [savedNotice, setSavedNotice] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const updateField = <K extends keyof BrandConfig>(key: K, value: BrandConfig[K]) => {
    const next = { ...draft, [key]: value };
    setDraft(next);
    onPreview(next);
    setSavedNotice(false);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      await onSave(draft);
      setSavedNotice(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to save brand configuration");
    } finally {
      setSaving(false);
    }
  };

  const handleExportJson = () => {
    const blob = new Blob([JSON.stringify(draft, null, 2)], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "brand.config.json";
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <form onSubmit={handleSave} className="m3-card" style={{ display: "flex", flexDirection: "column", gap: 24 }}>
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: 12 }}>
        <div>
          <h2 style={{ margin: 0, fontSize: "1.25rem", fontWeight: 700 }}>White-Label Brand Customizer</h2>
          <p style={{ margin: "4px 0 0", fontSize: "0.88rem", color: "var(--md-sys-color-on-surface-variant)" }}>
            Configure studio identity, Material Design 3 seed palette, and attribution. Changes preview live and persist to <code className="mono">brand.config.json</code>.
          </p>
        </div>
        <div style={{ display: "flex", gap: 10 }}>
          <button type="button" className="m3-btn m3-btn-outlined" onClick={handleExportJson}>
            <Download size={16} />
            Export JSON
          </button>
          <button
            type="button"
            className="m3-btn m3-btn-tonal"
            onClick={() => {
              setDraft(DEFAULT_BRAND);
              onPreview(DEFAULT_BRAND);
            }}
          >
            <RotateCcw size={16} />
            Reset
          </button>
        </div>
      </div>

      <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(260px, 1fr))", gap: 18 }}>
        <div className="form-field">
          <label className="form-label" htmlFor="wl-brand-name">Brand Name</label>
          <input
            id="wl-brand-name"
            className="m3-input"
            value={draft.brandName}
            maxLength={60}
            required
            onChange={(e) => updateField("brandName", e.target.value)}
          />
        </div>

        <div className="form-field">
          <label className="form-label" htmlFor="wl-monogram">Monogram (1–4 chars)</label>
          <input
            id="wl-monogram"
            className="m3-input mono"
            value={draft.monogram}
            maxLength={4}
            required
            onChange={(e) => updateField("monogram", e.target.value.toUpperCase())}
          />
        </div>

        <div className="form-field">
          <label className="form-label" htmlFor="wl-tagline">Tagline</label>
          <input
            id="wl-tagline"
            className="m3-input"
            value={draft.tagline}
            maxLength={120}
            onChange={(e) => updateField("tagline", e.target.value)}
          />
        </div>

        <div className="form-field">
          <label className="form-label" htmlFor="wl-logo-url">Custom Logo URL (optional)</label>
          <input
            id="wl-logo-url"
            className="m3-input"
            type="url"
            placeholder="https://example.com/logo.svg"
            value={draft.logoUrl}
            onChange={(e) => updateField("logoUrl", e.target.value)}
          />
        </div>

        <div className="form-field">
          <label className="form-label" htmlFor="wl-support-url">Support / Docs URL</label>
          <input
            id="wl-support-url"
            className="m3-input"
            type="url"
            value={draft.supportUrl}
            onChange={(e) => updateField("supportUrl", e.target.value)}
          />
        </div>

        <div className="form-field">
          <label className="form-label" htmlFor="wl-model-label">Engine Badge Label</label>
          <input
            id="wl-model-label"
            className="m3-input"
            value={draft.modelLabel}
            maxLength={60}
            onChange={(e) => updateField("modelLabel", e.target.value)}
          />
        </div>
      </div>

      <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(260px, 1fr))", gap: 20, alignItems: "start" }}>
        <div className="form-field">
          <span className="form-label">Material 3 Seed Color</span>
          <div style={{ display: "flex", alignItems: "center", gap: 10, flexWrap: "wrap" }}>
            <input
              type="color"
              aria-label="Custom M3 seed color"
              value={draft.seedColor}
              onChange={(e) => updateField("seedColor", e.target.value)}
              style={{ width: 44, height: 38, border: "none", borderRadius: 8, cursor: "pointer", background: "transparent" }}
            />
            <span className="mono" style={{ fontSize: "0.85rem", fontWeight: 600 }}>{draft.seedColor.toUpperCase()}</span>
          </div>
          <div className="chip-row" style={{ marginTop: 6 }}>
            {CURATED_SEED_COLORS.map((preset) => (
              <button
                key={preset.hex}
                type="button"
                className={`m3-chip ${draft.seedColor.toLowerCase() === preset.hex.toLowerCase() ? "selected" : ""}`}
                onClick={() => updateField("seedColor", preset.hex)}
                style={{ display: "inline-flex", alignItems: "center", gap: 6 }}
              >
                <span style={{ width: 10, height: 10, borderRadius: "50%", backgroundColor: preset.hex }} />
                {preset.name}
              </button>
            ))}
          </div>
        </div>

        <div style={{ display: "flex", flexDirection: "column", gap: 14 }}>
          <div className="form-field">
            <span className="form-label">Surface Appearance</span>
            <div className="m3-segmented" style={{ maxWidth: 260 }}>
              <button
                type="button"
                className={draft.themeMode === "light" ? "selected" : ""}
                onClick={() => updateField("themeMode", "light")}
              >
                <Sun size={15} />
                Light
              </button>
              <button
                type="button"
                className={draft.themeMode === "dark" ? "selected" : ""}
                onClick={() => updateField("themeMode", "dark")}
              >
                <Moon size={15} />
                Dark
              </button>
            </div>
          </div>

          <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", maxWidth: 320 }}>
            <span className="form-label" style={{ margin: 0 }}>Show Engine Attribution Card</span>
            <button
              type="button"
              role="switch"
              aria-checked={draft.showModelBadge}
              className="m3-switch"
              onClick={() => updateField("showModelBadge", !draft.showModelBadge)}
            >
              <span className="m3-switch-thumb" />
            </button>
          </div>
        </div>
      </div>

      {error && (
        <div style={{ padding: "12px 16px", borderRadius: 12, backgroundColor: "var(--md-sys-color-error-container)", color: "var(--md-sys-color-on-error-container)", fontSize: "0.88rem" }}>
          {error}
        </div>
      )}

      <div style={{ display: "flex", alignItems: "center", gap: 12 }}>
        <button type="submit" className="m3-btn m3-btn-filled" disabled={saving}>
          {saving ? "Saving..." : "Save Brand Configuration"}
        </button>
        {savedNotice && (
          <span style={{ display: "inline-flex", alignItems: "center", gap: 6, fontSize: "0.86rem", fontWeight: 600, color: "var(--md-sys-color-success)" }}>
            <Check size={16} />
            Saved to brand.config.json
          </span>
        )}
      </div>
    </form>
  );
}
