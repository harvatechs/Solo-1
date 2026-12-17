import { ArrowDown, Terminal } from "lucide-react";
import { HERO_SPECS, SITE_META } from "../content/solo1Data";
import "./HeroSection.css";

export function HeroSection() {
  return (
    <section id="top" className="hero-section">
      <div className="container">
        <div className="hero-grid">
          <div className="hero-copy">
            <h1 className="hero-title" data-hero-reveal>
              Every voice deserves effortless clarity.
            </h1>
            <p className="hero-lead" data-hero-reveal>
              Solo-1 by {SITE_META.org} is an edge-native, 48 kHz full-band speech
              enhancement engine. It strips background noise and room echo while
              delivering ITU-R BS.1770-4 broadcast loudness mastering in 12.1M
              parameters — with zero cloud dependency.
            </p>
            <div className="hero-actions" data-hero-reveal>
              <a href="#demo" className="btn btn-primary">
                <span>Audition A/B Deck</span>
                <ArrowDown size={16} aria-hidden="true" />
              </a>
              <a href="#formats" className="btn btn-secondary">
                <Terminal size={15} aria-hidden="true" />
                <span>Quickstart & Weights</span>
              </a>
            </div>
          </div>

          <aside className="hero-spec-panel" aria-label="Model specifications" data-hero-reveal>
            <div className="hero-spec-header">
              <span className="mono hero-spec-id">SOLO-1 · SPECIFICATION</span>
              <span className="mono hero-spec-status">EDGE-NATIVE</span>
            </div>
            <dl className="hero-spec-list">
              {HERO_SPECS.map((item) => (
                <div key={item.label} className="hero-spec-row">
                  <dt className="hero-spec-label">{item.label}</dt>
                  <dd className="hero-spec-value mono">{item.value}</dd>
                </div>
              ))}
            </dl>
          </aside>
        </div>
        <div className="rule-x hero-divider" aria-hidden="true" />
      </div>
    </section>
  );
}
