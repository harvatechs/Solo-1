import { useEffect, useRef } from "react";
import { gsap, prefersReducedMotion } from "./lib/gsap";
import { Navbar } from "./components/Navbar";
import { HeroSection } from "./components/HeroSection";
import { AcousticDeck } from "./components/AcousticDeck";
import { ArchitectureSection } from "./components/ArchitectureSection";
import { VoicesAndMastering } from "./components/VoicesAndMastering";
import { IntegrationsSection } from "./components/IntegrationsSection";
import { FormatsAndFooter } from "./components/FormatsAndFooter";

export function App() {
  const rootRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    if (prefersReducedMotion() || !rootRef.current) return;

    const ctx = gsap.context(() => {
      gsap.from("[data-hero-reveal]", {
        y: 16,
        opacity: 0,
        duration: 0.65,
        stagger: 0.06,
        ease: "power3.out",
        clearProps: "transform,opacity",
      });

      gsap.utils.toArray<HTMLElement>(".rule-x").forEach((rule) => {
        gsap.from(rule, {
          scaleX: 0,
          duration: 0.7,
          ease: "power3.out",
          clearProps: "transform",
          scrollTrigger: {
            trigger: rule,
            start: "top 90%",
            once: true,
          },
        });
      });

      gsap.utils.toArray<HTMLElement>("[data-scroll-reveal]").forEach((el) => {
        gsap.from(el, {
          y: 18,
          opacity: 0,
          duration: 0.6,
          ease: "power3.out",
          clearProps: "transform,opacity",
          scrollTrigger: {
            trigger: el,
            start: "top 88%",
            once: true,
          },
        });
      });
    }, rootRef);

    return () => ctx.revert();
  }, []);

  return (
    <div ref={rootRef}>
      <a href="#main-content" className="sr-only">
        Skip to main content
      </a>
      <Navbar />
      <main id="main-content">
        <HeroSection />
        <AcousticDeck />
        <ArchitectureSection />
        <VoicesAndMastering />
        <IntegrationsSection />
        <FormatsAndFooter />
      </main>
    </div>
  );
}

export default App;
