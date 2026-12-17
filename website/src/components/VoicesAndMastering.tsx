import { MASTERING_PROFILES } from "../content/solo1Data";
import "./VoicesAndMastering.css";

export function VoicesAndMastering() {
  return (
    <section id="voices" className="vm-section">
      <div className="container">
        <div className="rule-x vm-top-rule" aria-hidden="true" />

        <div className="vm-layout">
          {/* Two Voices */}
          <div className="vm-col" data-scroll-reveal>
            <h2 className="section-title">Two voices. Zero compromise.</h2>
            <p className="section-desc">
              Choose between complete studio isolation or natural room air. Both
              variants share the same 12.1M-parameter backbone and optional{" "}
              <code className="mono inline-code">ChannelMode.PRESERVE</code> joint
              stereo envelope.
            </p>

            <div className="vm-voice-list">
              <article className="vm-voice-item">
                <div className="vm-voice-head">
                  <h3 className="mono vm-voice-name">solo-1-direct</h3>
                  <span className="vm-tag mono">DEFAULT · NEAR-ZERO FLOOR</span>
                </div>
                <p className="vm-voice-copy">
                  Pure vocal isolation. Background hum, keyboard clicks, fans, and
                  harsh room echo fall away completely — built for solo voice,
                  tutorials, and noisy rooms.
                </p>
              </article>

              <article className="vm-voice-item">
                <div className="vm-voice-head">
                  <h3 className="mono vm-voice-name">solo-1-organic</h3>
                  <span className="vm-tag mono">BREATHABLE · ROOM AIR</span>
                </div>
                <p className="vm-voice-copy">
                  Preserves organic room air, breath, and human warmth while
                  removing distracting noise — ideal for treated rooms, interviews,
                  and multi-speaker takes.
                </p>
              </article>
            </div>
          </div>

          {/* ITU-R BS.1770-4 Mastering Profiles */}
          <div className="vm-col" data-scroll-reveal>
            <h2 className="section-title">Broadcast mastering built in.</h2>
            <p className="section-desc">
              Integrated ITU-R BS.1770-4 K-weighted loudness targeting paired with
              a 4x-oversampled true-peak limiter.
            </p>

            <div className="vm-profile-table-wrap">
              <table className="vm-profile-table">
                <thead>
                  <tr>
                    <th>Profile</th>
                    <th>Target</th>
                    <th>Ceiling</th>
                    <th>Intended Use</th>
                  </tr>
                </thead>
                <tbody>
                  {MASTERING_PROFILES.map((prof) => (
                    <tr key={prof.name}>
                      <td className="mono vm-prof-name">{prof.name}</td>
                      <td className="mono">{prof.lufs}</td>
                      <td className="mono">{prof.ceiling}</td>
                      <td>{prof.useCase}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
