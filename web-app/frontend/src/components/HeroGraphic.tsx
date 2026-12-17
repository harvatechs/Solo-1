export function HeroGraphic() {
  return (
    <svg
      viewBox="0 0 280 140"
      width="100%"
      height="136"
      role="img"
      aria-label="Full-band acoustic spectrum geometry"
      style={{ display: "block", maxWidth: 280, marginLeft: "auto" }}
    >
      <rect x="8" y="16" width="264" height="108" rx="20" fill="var(--md-sys-color-surface-container-lowest)" opacity="0.72" />
      {[
        { x: 34, h: 36, c: "var(--m3-tile-amber-bg)" },
        { x: 54, h: 64, c: "var(--md-sys-color-primary)" },
        { x: 74, h: 86, c: "var(--md-sys-color-primary)" },
        { x: 94, h: 52, c: "var(--m3-tile-coral-bg)" },
        { x: 114, h: 92, c: "var(--md-sys-color-primary)" },
        { x: 134, h: 74, c: "var(--m3-tile-amber-bg)" },
        { x: 154, h: 98, c: "var(--md-sys-color-primary)" },
        { x: 174, h: 60, c: "var(--m3-tile-coral-bg)" },
        { x: 194, h: 82, c: "var(--md-sys-color-primary)" },
        { x: 214, h: 48, c: "var(--m3-tile-amber-bg)" },
        { x: 234, h: 32, c: "var(--md-sys-color-primary)" },
      ].map((bar) => (
        <rect
          key={bar.x}
          x={bar.x}
          y={70 - bar.h / 2}
          width="11"
          height={bar.h}
          rx="5.5"
          fill={bar.c}
        />
      ))}
    </svg>
  );
}
