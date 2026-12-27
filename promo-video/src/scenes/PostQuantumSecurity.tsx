import {
  Easing,
  Interactive,
  interpolate,
  useCurrentFrame,
} from "remotion";
import { ArterialShockwave, DraftingFrame } from "../components/BloodOverlays";
import { displayFont, monoFont } from "../fonts";

const PILLARS = [
  {
    code: "NIST FIPS 203",
    title: "ML-KEM-768 + X25519",
    stat: "35 µs",
    sub: "decaps · 1,184 B key · FO implicit rejection",
    delay: 10,
  },
  {
    code: "HW AEAD TRANSPORT",
    title: "AES-256-GCM & ChaCha20",
    stat: "5.4 GB/s",
    sub: "AES-NI accelerated · monotonic anti-replay",
    delay: 20,
  },
  {
    code: "FORMAL PROOF",
    title: "pkg/verify Model Check",
    stat: "26/26",
    sub: "constant-time ct_eq · 3-try lockout · 0 unsafe",
    delay: 30,
  },
] as const;

const PostQuantumSecurityInner = () => {
  const frame = useCurrentFrame();

  return (
    <>
      <div
        style={{
          position: "absolute",
          inset: 0,
          backgroundColor: "#08080B",
          backgroundImage:
            "linear-gradient(rgba(217,20,58,0.06) 1px, transparent 1px), linear-gradient(90deg, rgba(217,20,58,0.06) 1px, transparent 1px)",
          backgroundSize: "48px 48px",
        }}
      />
      <div
        style={{
          position: "absolute",
          right: -120,
          top: -80,
          width: 900,
          height: 900,
          background:
            "radial-gradient(circle, rgba(217,20,58,0.28) 0%, rgba(217,20,58,0) 68%)",
        }}
      />

      <ArterialShockwave cx="82%" cy="28%" maxSize={620} />

      <DraftingFrame
        code="04 // POST-QUANTUM CRYPTOGRAPHY"
        label="PURE BLOOD · ZERO UNSAFE · QUANTUM-RESISTANT"
      />

      <div style={{ position: "absolute", top: 126, left: 104, right: 104 }}>
        <div
          style={{
            fontFamily: monoFont,
            fontSize: 23,
            letterSpacing: "0.22em",
            color: "#FF2247",
            marginBottom: 14,
          }}
        >
          DEFENSE IN DEPTH · HYBRID LATTICE + ECDH
        </div>

        <div style={{ overflow: "hidden", marginBottom: 52 }}>
          <Interactive.Div
            name="PostQuantum Headline"
            style={{
              fontFamily: displayFont,
              fontSize: 102,
              fontWeight: 700,
              letterSpacing: "-0.03em",
              lineHeight: 0.98,
              color: "#FFFFFF",
              translate: interpolate(frame, [4, 24], ["0px 115px", "0px 0px"], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
                easing: Easing.bezier(0.16, 1, 0.3, 1),
              }),
            }}
          >
            Post-quantum ready.{" "}
            <span style={{ color: "#FF1E42" }}>Formally proved.</span>
          </Interactive.Div>
        </div>

        <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr 1fr", gap: 26 }}>
          {PILLARS.map((item) => {
            const p = interpolate(frame, [item.delay, item.delay + 18], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
              easing: Easing.bezier(0.16, 1, 0.3, 1),
            });
            return (
              <div
                key={item.code}
                style={{
                  padding: "34px 32px",
                  backgroundColor: "rgba(14, 15, 20, 0.94)",
                  borderTop: "4px solid #FF1E42",
                  borderLeft: "1px solid rgba(255,255,255,0.12)",
                  borderRight: "1px solid rgba(255,255,255,0.12)",
                  borderBottom: "1px solid rgba(255,255,255,0.12)",
                  display: "flex",
                  flexDirection: "column",
                  gap: 16,
                  opacity: p,
                  translate: `0px ${(1 - p) * 34}px`,
                }}
              >
                <div style={{ fontFamily: monoFont, fontSize: 18, letterSpacing: "0.16em", color: "#FF3358" }}>
                  {item.code}
                </div>
                <div style={{ fontFamily: displayFont, fontSize: 34, fontWeight: 700, color: "#FFFFFF" }}>
                  {item.title}
                </div>
                <div
                  style={{
                    fontFamily: displayFont,
                    fontSize: 98,
                    fontWeight: 700,
                    lineHeight: 0.94,
                    color: "#FFFFFF",
                    letterSpacing: "-0.04em",
                    marginTop: 8,
                  }}
                >
                  {item.stat}
                </div>
                <div style={{ fontFamily: monoFont, fontSize: 19, lineHeight: 1.45, color: "#A1A6B3" }}>
                  {item.sub}
                </div>
              </div>
            );
          })}
        </div>

        <div
          style={{
            marginTop: 34,
            padding: "20px 28px",
            backgroundColor: "rgba(217, 20, 58, 0.12)",
            border: "1px solid rgba(255, 34, 71, 0.6)",
            display: "flex",
            justifyContent: "space-between",
            fontFamily: monoFont,
            fontSize: 22,
            color: "#F4F4F6",
            opacity: interpolate(frame, [42, 58], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
            }),
          }}
        >
          <span>SHA3-256 · SHA3-512 · SHAKE128/256 · HKDF · ED25519</span>
          <span style={{ color: "#10B981", fontWeight: 700 }}>HYBRID HANDSHAKE: 702 µs</span>
        </div>
      </div>
    </>
  );
};

export const PostQuantumSecurity = Interactive.create({
  Component: PostQuantumSecurityInner,
  layout: "absolute-fill",
  schema: { ...Interactive.backgroundSchema },
});
