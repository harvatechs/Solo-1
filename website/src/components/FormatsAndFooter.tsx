import { ArrowUpRight } from "lucide-react";
import { SITE_META, WEIGHT_FORMATS } from "../content/solo1Data";
import "./FormatsAndFooter.css";

export function FormatsAndFooter() {
  return (
    <>
      <section id="formats" className="fmt-section">
        <div className="container">
          <div className="section-header" data-scroll-reveal>
            <h2 className="section-title">Production weight formats.</h2>
            <p className="section-desc">
              Four pre-packaged distributions in <code className="mono inline-code">weights/</code>{" "}
              for both <code className="mono inline-code">direct</code> and{" "}
              <code className="mono inline-code">organic</code> acoustic variants.
            </p>
          </div>

          <div className="fmt-table-wrap" data-scroll-reveal>
            <table className="fmt-table">
              <thead>
                <tr>
                  <th>Format</th>
                  <th>Precision</th>
                  <th>Disk Size</th>
                  <th>Target Runtime</th>
                  <th>Artifact Path</th>
                </tr>
              </thead>
              <tbody>
                {WEIGHT_FORMATS.map((row) => (
                  <tr key={row.extension}>
                    <td className="fmt-name">{row.format}</td>
                    <td className="mono">{row.precision}</td>
                    <td className="mono fmt-size">{row.diskSize}</td>
                    <td>{row.targetRuntime}</td>
                    <td className="mono fmt-path">{row.artifactPath}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="fmt-quickstart" data-scroll-reveal>
            <div className="fmt-qs-copy">
              <h3 className="fmt-qs-title">Install the Python SDK &amp; CLI</h3>
              <p className="fmt-qs-desc">
                Requires Python 3.9+. Runs locally with ONNX Runtime and includes
                the <code className="mono inline-code">solo1-enhance</code> CLI and{" "}
                <code className="mono inline-code">.soloker</code> inspector.
              </p>
            </div>
            <pre className="fmt-qs-cmd mono">
              <code>{`pip install -e .\nsolo1-enhance raw_voice.wav solo1_master.wav --variant direct --profile intimate`}</code>
            </pre>
          </div>
        </div>
      </section>

      <footer className="site-footer">
        <div className="container">
          <div className="footer-grid">
            <div className="footer-brand">
              <div className="footer-brand-row">
                <img src="./assets/solo-logo.png" alt="Solo-1 mark" width={24} height={24} className="nav-logo" />
                <span className="footer-wordmark">{SITE_META.name}</span>
              </div>
              <p className="footer-org">
                Open-sourced by <strong>{SITE_META.org}</strong> under the{" "}
                {SITE_META.license} License. Upstream architecture attribution:{" "}
                {SITE_META.upstreamAttribution}.
              </p>
            </div>

            <div className="footer-links-col">
              <h4 className="footer-col-title">Documentation</h4>
              <ul className="footer-links">
                <li>
                  <a href={`${SITE_META.repoUrl}/blob/main/MODEL_CARD.md`} target="_blank" rel="noopener noreferrer">
                    Model Card <ArrowUpRight size={13} aria-hidden="true" />
                  </a>
                </li>
                <li>
                  <a href={`${SITE_META.docsBase}/DEVELOPER_GUIDE.md`} target="_blank" rel="noopener noreferrer">
                    Developer Guide <ArrowUpRight size={13} aria-hidden="true" />
                  </a>
                </li>
                <li>
                  <a href={`${SITE_META.docsBase}/INTEGRATIONS.md`} target="_blank" rel="noopener noreferrer">
                    Integrations <ArrowUpRight size={13} aria-hidden="true" />
                  </a>
                </li>
                <li>
                  <a href={`${SITE_META.docsBase}/BYTE_LEVEL_ANALYSIS.md`} target="_blank" rel="noopener noreferrer">
                    Byte-Level Spec <ArrowUpRight size={13} aria-hidden="true" />
                  </a>
                </li>
              </ul>
            </div>

            <div className="footer-links-col">
              <h4 className="footer-col-title">Repository</h4>
              <ul className="footer-links">
                <li>
                  <a href={SITE_META.repoUrl} target="_blank" rel="noopener noreferrer">
                    GitHub Repository <ArrowUpRight size={13} aria-hidden="true" />
                  </a>
                </li>
                <li>
                  <a href={`${SITE_META.repoUrl}/blob/main/LICENSE`} target="_blank" rel="noopener noreferrer">
                    Apache-2.0 License <ArrowUpRight size={13} aria-hidden="true" />
                  </a>
                </li>
                <li>
                  <a href={`${SITE_META.repoUrl}/blob/main/SECURITY.md`} target="_blank" rel="noopener noreferrer">
                    Security Policy <ArrowUpRight size={13} aria-hidden="true" />
                  </a>
                </li>
              </ul>
            </div>
          </div>
        </div>
      </footer>
    </>
  );
}
