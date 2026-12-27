import {
  Easing,
  Interactive,
  interpolate,
  useCurrentFrame,
} from "remotion";
import { ArterialPulseLine, DraftingFrame } from "../components/BloodOverlays";
import { displayFont, monoFont } from "../fonts";

const METRICS = [
  {
    tag: "1080P BROWSER DELTA",
    value: "4,651",
    unit: "FPS",
    detail: "215 µs encode · 15 µs decode · 657 B/frame",
    barPct: 0.96,
    delay: 8,
    accent: true,
  },
  {
    tag: "1080P RAW GIGABIT LAN",
    value: "5,464",
    unit: "FPS",
    detail: "183 µs encode · 3 µs decode · 0-collision SIMD",
    barPct: 1.0,
    delay: 14,
    accent: true,
  },
  {
    tag: "1440P ZSTD P2P DELTA",
    value: "3,236",
    unit: "FPS",
    detail: "309 µs encode · 564 B wire (26,144× reduction)",
    barPct: 0.84,
    delay: 20,
    accent: false,
  },
  {
    tag: "AES-256-GCM (HW AES-NI)",
    value: "5.4",
    unit: "GB/s",
    detail: "24 µs round-trip per 64 KiB encrypted frame",
    barPct: 0.92,
    delay: 26,
    accent: false,
  },
  {
    tag: "BDK1 16B WIRE HEADER",
    value: "816M",
    unit: "hdr/s",
    detail: "heap_allocs_delta = 0 · @budget verified",
    barPct: 0.9,
    delay: 32,
    accent: false,
  },
  {
    tag: "ANDROID NATIVE C ZLIB",
    value: "14",
    unit: "µs",
    detail: "Live 3440×1440 tile decode · 36.5 KB signed APK",
    barPct: 0.98,
    delay: 38,
    accent: true,
  },
] as const;

const SpeedTelemetryInner = () => {
  const frame = useCurrentFrame();

  return (
    <>
      {/* Matte obsidian drafting grid + arterial radial bloom */}
      <div
        style={{
          position: "absolute",
          inset: 0,
          backgroundColor: "#08080B",
          backgroundImage:
            "linear-gradient(rgba(255,255,255,0.035) 1px, transparent 1px), linear-gradient(90deg, rgba(255,255,255,0.035) 1px, transparent 1px)",
          backgroundSize: "64px 64px",
        }}
      />
      <div
        style={{
          position: "absolute",
          left: -140,
          top: -120,
          width: 960,
          height: 960,
          background:
            "radial-gradient(circle, rgba(217,20,58,0.22) 0%, rgba(217,20,58,0) 68%)",
        }}
      />

      <DraftingFrame
        code="02 // MAXIMUM VELOCITY TELEMETRY"
        label="MEASURED BY BLOODDESK BENCH · RELEASE BUILD"
      />

      <div style={{ position: "absolute", top: 112, left: 100, right: 100 }}>
        <div
          style={{
            display: "flex",
            justifyContent: "space-between",
            alignItems: "flex-end",
            marginBottom: 42,
          }}
        >
          <div style={{ overflow: "hidden" }}>
            <Interactive.Div
              name="Velocity Headline"
              style={{
                fontFamily: displayFont,
                fontSize: 88,
                fontWeight: 700,
                letterSpacing: "-0.03em",
                lineHeight: 0.98,
                color: "#FFFFFF",
                translate: interpolate(frame, [2, 22], ["0px 96px", "0px 0px"], {
                  extrapolateLeft: "clamp",
                  extrapolateRight: "clamp",
                  easing: Easing.bezier(0.16, 1, 0.3, 1),
                }),
              }}
            >
              Arterial speed.{" "}
              <span style={{ color: "#FF1E42" }}>Measured live.</span>
            </Interactive.Div>
          </div>
          <ArterialPulseLine width={420} delayFrames={8} />
        </div>

        {/* 3x2 precision telemetry matrix */}
        <div
          style={{
            display: "grid",
            gridTemplateColumns: "1fr 1fr 1fr",
            gap: 24,
          }}
        >
          {METRICS.map((m) => {
            const p = interpolate(frame, [m.delay, m.delay + 18], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
              easing: Easing.bezier(0.16, 1, 0.3, 1),
            });
            const bar = interpolate(
              frame,
              [m.delay + 6, m.delay + 30],
              [0, m.barPct * 100],
              {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
                easing: Easing.bezier(0.16, 1, 0.3, 1),
              },
            );
            return (
              <div
                key={m.tag}
                style={{
                  padding: "28px 30px",
                  backgroundColor: m.accent
                    ? "rgba(217, 20, 58, 0.09)"
                    : "rgba(18, 19, 25, 0.92)",
                  border: m.accent
                    ? "1px solid rgba(255, 34, 71, 0.72)"
                    : "1px solid rgba(255, 255, 255, 0.12)",
                  display: "flex",
                  flexDirection: "column",
                  gap: 12,
                  opacity: p,
                  translate: `0px ${(1 - p) * 28}px`,
                }}
              >
                <div
                  style={{
                    fontFamily: monoFont,
                    fontSize: 17,
                    letterSpacing: "0.14em",
                    color: m.accent ? "#FF4262" : "#9499A6",
                  }}
                >
                  {m.tag}
                </div>
                <div
                  style={{
                    fontFamily: displayFont,
                    fontSize: 94,
                    fontWeight: 700,
                    lineHeight: 0.94,
                    letterSpacing: "-0.04em",
                    color: "#FFFFFF",
                  }}
                >
                  {m.value}
                  <span
                    style={{
                      fontSize: 34,
                      color: "#FF1E42",
                      marginLeft: 10,
                    }}
                  >
                    {m.unit}
                  </span>
                </div>
                <div
                  style={{
                    height: 6,
                    width: "100%",
                    backgroundColor: "rgba(255,255,255,0.07)",
                    marginTop: 6,
                  }}
                >
                  <div
                    style={{
                      height: "100%",
                      width: `${bar}%`,
                      backgroundColor: m.accent ? "#FF1E42" : "#D9143A",
                      boxShadow: m.accent
                        ? "0 0 18px rgba(255, 30, 66, 0.85)"
                        : "none",
                    }}
                  />
                </div>
                <div
                  style={{
                    fontFamily: monoFont,
                    fontSize: 18,
                    color: "rgba(244, 244, 246, 0.74)",
                    marginTop: 4,
                  }}
                >
                  {m.detail}
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </>
  );
};

export const SpeedTelemetry = Interactive.create({
  Component: SpeedTelemetryInner,
  layout: "absolute-fill",
  schema: { ...Interactive.backgroundSchema },
});
