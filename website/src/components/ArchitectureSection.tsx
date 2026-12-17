import { useState } from "react";
import { PIPELINE_STAGES, PipelineStage } from "../content/solo1Data";
import "./ArchitectureSection.css";

export function ArchitectureSection() {
  const [activeStage, setActiveStage] = useState<PipelineStage>(PIPELINE_STAGES[1]);

  return (
    <section id="architecture" className="arch-section">
      <div className="container">
        <div className="section-header" data-scroll-reveal>
          <h2 className="section-title">Stateless dual-branch TCN architecture.</h2>
          <p className="section-desc">
            Solo-1 replaces sequential recurrent GRUs with 1D depthwise-separable
            Temporal Convolutional Network blocks over 200-frame windows, making
            execution deterministic and NPU-ready across every runtime.
          </p>
        </div>

        <div className="arch-grid" data-scroll-reveal>
          {/* Stage Selector List */}
          <div className="arch-stages" role="tablist" aria-label="Pipeline stages">
            {PIPELINE_STAGES.map((stage) => {
              const selected = stage.id === activeStage.id;
              return (
                <button
                  key={stage.id}
                  type="button"
                  role="tab"
                  aria-selected={selected}
                  className={`arch-stage-btn ${selected ? "is-selected" : ""}`}
                  onClick={() => setActiveStage(stage)}
                >
                  <span className="arch-stage-idx mono">{stage.index}</span>
                  <div className="arch-stage-text">
                    <span className="arch-stage-title">{stage.title}</span>
                    <span className="arch-stage-sub mono">{stage.subtitle}</span>
                  </div>
                </button>
              );
            })}
          </div>

          {/* Active Stage Inspector + Geometric Signal Diagram */}
          <div className="arch-detail" role="tabpanel" aria-label={activeStage.title}>
            <div className="arch-diagram" aria-hidden="true">
              <svg viewBox="0 0 640 132" className="arch-svg" fill="none">
                <rect
                  x="8"
                  y="36"
                  width="160"
                  height="60"
                  rx="8"
                  className={`svg-node ${activeStage.id === "conditioning" ? "is-active" : ""}`}
                />
                <text x="88" y="62" textAnchor="middle" className="svg-label">
                  Polyphase + STFT
                </text>
                <text x="88" y="80" textAnchor="middle" className="svg-sub">
                  N=960 · 481 bins
                </text>

                <line x1="168" y1="66" x2="218" y2="66" className="svg-wire" />
                <polygon points="218,62 226,66 218,70" className="svg-arrow" />

                <rect
                  x="226"
                  y="20"
                  width="188"
                  height="92"
                  rx="8"
                  className={`svg-node ${activeStage.id === "tcn" ? "is-active" : ""}`}
                />
                <text x="320" y="48" textAnchor="middle" className="svg-label">
                  Stateless 1D TCN
                </text>
                <text x="320" y="68" textAnchor="middle" className="svg-sub">
                  ERB (32) + DF FIR (96)
                </text>
                <text x="320" y="86" textAnchor="middle" className="svg-sub">
                  200 frames · 12.1M
                </text>

                <line x1="414" y1="66" x2="464" y2="66" className="svg-wire" />
                <polygon points="464,62 472,66 464,70" className="svg-arrow" />

                <rect
                  x="472"
                  y="36"
                  width="160"
                  height="60"
                  rx="8"
                  className={`svg-node ${activeStage.id === "mastering" ? "is-active" : ""}`}
                />
                <text x="552" y="62" textAnchor="middle" className="svg-label">
                  iSTFT + BS.1770-4
                </text>
                <text x="552" y="80" textAnchor="middle" className="svg-sub">
                  LUFS + -1.0 dBFS TP
                </text>
              </svg>
            </div>

            <div className="arch-detail-body">
              <h3 className="arch-detail-title">{activeStage.title}</h3>
              <p className="arch-detail-summary">{activeStage.summary}</p>
              <dl className="arch-specs-grid">
                {activeStage.specs.map((spec) => (
                  <div key={spec.label} className="arch-spec-cell">
                    <dt>{spec.label}</dt>
                    <dd className="mono">{spec.value}</dd>
                  </div>
                ))}
              </dl>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
