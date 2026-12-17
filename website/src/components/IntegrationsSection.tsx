import { useState } from "react";
import { Check, Copy } from "lucide-react";
import { INTEGRATIONS, IntegrationSnippet } from "../content/solo1Data";
import "./IntegrationsSection.css";

export function IntegrationsSection() {
  const [active, setActive] = useState<IntegrationSnippet>(INTEGRATIONS[0]);
  const [copied, setCopied] = useState(false);

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(active.code);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      /* clipboard permission denied */
    }
  };

  return (
    <section id="integrations" className="int-section">
      <div className="container">
        <div className="section-header" data-scroll-reveal>
          <h2 className="section-title">Build anywhere. One tensor contract.</h2>
          <p className="section-desc">
            Every runtime shares the same full-band STFT contract (48 kHz, N=960,
            hop=480, 200-frame chunks). Drop Solo-1 into mobile apps, browsers,
            audio plugins, or edge daemons.
          </p>
        </div>

        <div className="int-deck" data-scroll-reveal>
          <div className="int-tabs" role="tablist" aria-label="Language and runtime integrations">
            {INTEGRATIONS.map((item) => {
              const selected = item.id === active.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  role="tab"
                  aria-selected={selected}
                  className={`int-tab ${selected ? "is-selected" : ""}`}
                  onClick={() => {
                    setActive(item);
                    setCopied(false);
                  }}
                >
                  {item.label}
                </button>
              );
            })}
          </div>

          <div className="int-panel" role="tabpanel" aria-label={`${active.label} integration`}>
            <div className="int-panel-bar">
              <div className="int-meta">
                <span className="mono int-runtime">{active.runtime}</span>
                <span className="mono int-weight">{active.weightFile}</span>
              </div>
              <button
                type="button"
                className="int-copy-btn mono"
                onClick={handleCopy}
                aria-label="Copy code snippet"
              >
                {copied ? <Check size={14} aria-hidden="true" /> : <Copy size={14} aria-hidden="true" />}
                <span>{copied ? "Copied" : "Copy"}</span>
              </button>
            </div>

            <pre className="int-pre">
              <code className="mono">{active.code}</code>
            </pre>
          </div>
        </div>
      </div>
    </section>
  );
}
