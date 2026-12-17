import { useState } from "react";
import { ArrowUpRight, Menu, X } from "lucide-react";
import { SITE_META } from "../content/solo1Data";
import "./Navbar.css";

const NAV_LINKS = [
  { href: "#demo", label: "A/B Demo" },
  { href: "#architecture", label: "Architecture" },
  { href: "#voices", label: "Voices & Mastering" },
  { href: "#integrations", label: "Integrations" },
  { href: "#formats", label: "Weights" },
];

export function Navbar() {
  const [menuOpen, setMenuOpen] = useState(false);

  return (
    <header className="nav-header">
      <div className="container nav-inner">
        <a href="#top" className="nav-brand" aria-label="Solo-1 Home">
          <img src="./assets/solo-logo.png" alt="Solo-1 mark" width={28} height={28} className="nav-logo" />
          <span className="nav-wordmark">{SITE_META.name}</span>
          <span className="nav-version mono">v{SITE_META.version}</span>
        </a>

        <nav className="nav-links" aria-label="Primary navigation">
          {NAV_LINKS.map((link) => (
            <a key={link.href} href={link.href} className="nav-link">
              {link.label}
            </a>
          ))}
        </nav>

        <div className="nav-actions">
          <a
            href={SITE_META.repoUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="btn btn-secondary nav-github-btn"
          >
            <span>GitHub</span>
            <ArrowUpRight size={15} aria-hidden="true" />
          </a>

          <button
            type="button"
            className="nav-menu-toggle"
            aria-label={menuOpen ? "Close navigation menu" : "Open navigation menu"}
            aria-expanded={menuOpen}
            aria-controls="mobile-nav-drawer"
            onClick={() => setMenuOpen((prev) => !prev)}
          >
            {menuOpen ? <X size={20} aria-hidden="true" /> : <Menu size={20} aria-hidden="true" />}
          </button>
        </div>
      </div>

      {menuOpen && (
        <nav
          id="mobile-nav-drawer"
          className="nav-mobile-drawer"
          aria-label="Mobile navigation"
        >
          <div className="container nav-mobile-inner">
            {NAV_LINKS.map((link) => (
              <a
                key={link.href}
                href={link.href}
                className="nav-mobile-link"
                onClick={() => setMenuOpen(false)}
              >
                {link.label}
              </a>
            ))}
            <a
              href={SITE_META.repoUrl}
              target="_blank"
              rel="noopener noreferrer"
              className="btn btn-primary nav-mobile-cta"
              onClick={() => setMenuOpen(false)}
            >
              <span>View on GitHub</span>
              <ArrowUpRight size={15} aria-hidden="true" />
            </a>
          </div>
        </nav>
      )}
    </header>
  );
}
