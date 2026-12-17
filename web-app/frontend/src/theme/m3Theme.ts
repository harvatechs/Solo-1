function hexToRgb(hex: string): [number, number, number] {
  const clean = hex.replace("#", "");
  const num = parseInt(clean, 16);
  return [(num >> 16) & 255, (num >> 8) & 255, num & 255];
}

function rgbToHsl(r: number, g: number, b: number): [number, number, number] {
  const rn = r / 255;
  const gn = g / 255;
  const bn = b / 255;
  const max = Math.max(rn, gn, bn);
  const min = Math.min(rn, gn, bn);
  let h = 0;
  let s = 0;
  const l = (max + min) / 2;

  if (max !== min) {
    const d = max - min;
    s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
    switch (max) {
      case rn:
        h = (gn - bn) / d + (gn < bn ? 6 : 0);
        break;
      case gn:
        h = (bn - rn) / d + 2;
        break;
      default:
        h = (rn - gn) / d + 4;
        break;
    }
    h /= 6;
  }
  return [Math.round(h * 360), Math.round(s * 100), Math.round(l * 100)];
}

function hsl(h: number, s: number, l: number): string {
  const hue = ((h % 360) + 360) % 360;
  const sat = Math.max(0, Math.min(100, s));
  const lig = Math.max(0, Math.min(100, l));
  return `hsl(${hue}, ${sat}%, ${lig}%)`;
}

export function applyM3Theme(seedColor: string, mode: "light" | "dark"): void {
  const [r, g, b] = hexToRgb(seedColor || "#4E3FE0");
  const [h, s] = rgbToHsl(r, g, b);
  const sat = Math.max(48, Math.min(92, s));
  const secH = (h + 24) % 360;
  const terH = (h + 95) % 360; // Expressive warm/rose/coral complement

  const root = document.documentElement;
  root.dataset.theme = mode;

  const tokens: Record<string, string> =
    mode === "light"
      ? {
          "--md-sys-color-primary": hsl(h, sat, 46),
          "--md-sys-color-on-primary": "#FFFFFF",
          "--md-sys-color-primary-container": hsl(h, Math.min(88, sat + 6), 90),
          "--md-sys-color-on-primary-container": hsl(h, sat, 18),
          "--md-sys-color-secondary": hsl(secH, 28, 42),
          "--md-sys-color-on-secondary": "#FFFFFF",
          "--md-sys-color-secondary-container": hsl(secH, 42, 91),
          "--md-sys-color-on-secondary-container": hsl(secH, 32, 18),
          "--md-sys-color-tertiary": hsl(terH, 74, 48),
          "--md-sys-color-on-tertiary": "#FFFFFF",
          "--md-sys-color-tertiary-container": hsl(terH, 78, 92),
          "--md-sys-color-on-tertiary-container": hsl(terH, 62, 18),

          "--md-sys-color-surface": hsl(h, 24, 99),
          "--md-sys-color-surface-dim": hsl(h, 16, 92),
          "--md-sys-color-surface-container-lowest": "#FFFFFF",
          "--md-sys-color-surface-container-low": hsl(h, 26, 97),
          "--md-sys-color-surface-container": hsl(h, 22, 94),
          "--md-sys-color-surface-container-high": hsl(h, 20, 91),
          "--md-sys-color-surface-container-highest": hsl(h, 18, 88),

          "--md-sys-color-on-surface": hsl(h, 18, 12),
          "--md-sys-color-on-surface-variant": hsl(h, 14, 34),
          "--md-sys-color-outline": hsl(h, 12, 52),
          "--md-sys-color-outline-variant": hsl(h, 18, 84),

          "--md-sys-color-error": "#B3261E",
          "--md-sys-color-on-error": "#FFFFFF",
          "--md-sys-color-error-container": "#F9DEDC",
          "--md-sys-color-on-error-container": "#410E0B",

          "--md-sys-color-success": "#146C2E",
          "--md-sys-color-success-container": "#C4EED0",
          "--md-sys-color-on-success-container": "#072711",

          /* Bold M3 Overview Tonal Cards (inspired by reference dashboard) */
          "--m3-tile-amber-bg": "#F3CB5B",
          "--m3-tile-amber-fg": "#231A00",
          "--m3-tile-primary-bg": hsl(h, sat, 40),
          "--m3-tile-primary-fg": "#FFFFFF",
          "--m3-tile-coral-bg": "#EA4E89",
          "--m3-tile-coral-fg": "#FFFFFF",
          "--m3-tile-lavender-bg": hsl(h, Math.min(82, sat), 84),
          "--m3-tile-lavender-fg": hsl(h, sat, 18),
        }
      : {
          "--md-sys-color-primary": hsl(h, Math.min(90, sat + 4), 76),
          "--md-sys-color-on-primary": hsl(h, sat, 16),
          "--md-sys-color-primary-container": hsl(h, sat, 28),
          "--md-sys-color-on-primary-container": hsl(h, 88, 92),
          "--md-sys-color-secondary": hsl(secH, 36, 76),
          "--md-sys-color-on-secondary": hsl(secH, 32, 16),
          "--md-sys-color-secondary-container": hsl(secH, 28, 26),
          "--md-sys-color-on-secondary-container": hsl(secH, 46, 90),
          "--md-sys-color-tertiary": hsl(terH, 76, 76),
          "--md-sys-color-on-tertiary": hsl(terH, 60, 16),
          "--md-sys-color-tertiary-container": hsl(terH, 52, 28),
          "--md-sys-color-on-tertiary-container": hsl(terH, 80, 92),

          "--md-sys-color-surface": hsl(h, 16, 8),
          "--md-sys-color-surface-dim": hsl(h, 16, 6),
          "--md-sys-color-surface-container-lowest": hsl(h, 18, 5),
          "--md-sys-color-surface-container-low": hsl(h, 16, 11),
          "--md-sys-color-surface-container": hsl(h, 15, 14),
          "--md-sys-color-surface-container-high": hsl(h, 14, 18),
          "--md-sys-color-surface-container-highest": hsl(h, 14, 22),

          "--md-sys-color-on-surface": hsl(h, 18, 93),
          "--md-sys-color-on-surface-variant": hsl(h, 14, 74),
          "--md-sys-color-outline": hsl(h, 12, 54),
          "--md-sys-color-outline-variant": hsl(h, 14, 26),

          "--md-sys-color-error": "#F2B8B5",
          "--md-sys-color-on-error": "#601410",
          "--md-sys-color-error-container": "#8C1D18",
          "--md-sys-color-on-error-container": "#F9DEDC",

          "--md-sys-color-success": "#6DD58C",
          "--md-sys-color-success-container": "#0F5223",
          "--md-sys-color-on-success-container": "#C4EED0",

          "--m3-tile-amber-bg": "#5E4800",
          "--m3-tile-amber-fg": "#FFE082",
          "--m3-tile-primary-bg": hsl(h, sat, 32),
          "--m3-tile-primary-fg": "#FFFFFF",
          "--m3-tile-coral-bg": "#7D1D48",
          "--m3-tile-coral-fg": "#FFD8E6",
          "--m3-tile-lavender-bg": hsl(h, 34, 26),
          "--m3-tile-lavender-fg": hsl(h, 75, 92),
        };

  for (const [key, val] of Object.entries(tokens)) {
    root.style.setProperty(key, val);
  }
}

export const CURATED_SEED_COLORS = [
  { name: "Studio Indigo", hex: "#4E3FE0" },
  { name: "Cobalt Wave", hex: "#1B6EF3" },
  { name: "Deep Teal", hex: "#0F766E" },
  { name: "Crimson Velvet", hex: "#B91C1C" },
  { name: "Plum Broadcast", hex: "#7E22CE" },
  { name: "Forest Slate", hex: "#15803D" },
];
