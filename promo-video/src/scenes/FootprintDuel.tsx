import {
  Easing,
  Interactive,
  interpolate,
  useCurrentFrame,
} from "remotion";
import { DraftingFrame } from "../components/BloodOverlays";
import { displayFont, monoFont } from "../fonts";

const FootprintDuelInner = ({
  headline,
}: {
  readonly headline: string;
}) => {
  const frame = useCurrentFrame();

  const rustBarW = interpolate(frame, [16, 46], [0, 1080], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
  });
  const anyBarW = interpolate(frame, [24, 54], [0, 370], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
  });
  const bloodBarW = interpolate(frame, [34, 60], [0, 32], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
  });

  const ramCounter = interpolate(frame, [30, 62], [250, 5.4], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
  });

  return (
    <>
      {/* Matte obsidian drafting grid */}
      <div
        style={{
          position: "absolute",
          inset: 0,
          backgroundColor: "#09090C",
          backgroundImage:
            "linear-gradient(rgba(255,255,255,0.035) 1px, transparent 1px), linear-gradient(90deg, rgba(255,255,255,0.035) 1px, transparent 1px)",
          backgroundSize: "64px 64px",
        }}
      />

      {/* Subtle arterial darkroom light bloom on bottom-right */}
      <div
        style={{
          position: "absolute",
          right: -120,
          bottom: -140,
          width: 820,
          height: 820,
          background:
            "radial-gradient(circle, rgba(217,20,58,0.22) 0%, rgba(217,20,58,0.0) 68%)",
        }}
      />

      <DraftingFrame
        code="02 // ULTRA-LIGHTWEIGHT FOOTPRINT"
        label="BINARY SIZE & IDLE MEMORY BENCHMARK"
      />

      <div
        style={{
          position: "absolute",
          top: 138,
          left: 120,
          right: 120,
        }}
      >
        <div style={{ overflow: "hidden" }}>
          <Interactive.Div
            name="Footprint Headline"
            style={{
              fontFamily: displayFont,
              fontSize: 98,
              fontWeight: 700,
              letterSpacing: "-0.03em",
              lineHeight: 1.02,
              color: "#F4F4F6",
              translate: interpolate(
                frame,
                [4, 26],
                ["0px 110px", "0px 0px"],
                {
                  extrapolateLeft: "clamp",
                  extrapolateRight: "clamp",
                  easing: Easing.bezier(0.16, 1, 0.3, 1),
                },
              ),
            }}
          >
            {headline}{" "}
            <span style={{ color: "#D9143A" }}>Zero bloat.</span>
          </Interactive.Div>
        </div>

        {/* Two-column layout: Comparison Bars left, Hero Telemetry Callout right */}
        <div
          style={{
            display: "flex",
            justifyContent: "space-between",
            alignItems: "flex-end",
            marginTop: 72,
            gap: 64,
          }}
        >
          {/* Left: Precision scale bars */}
          <div style={{ width: 1080, display: "flex", flexDirection: "column", gap: 42 }}>
            {/* Row 1: RustDesk */}
            <div
              style={{
                opacity: interpolate(frame, [12, 26], [0, 1], {
                  extrapolateLeft: "clamp",
                  extrapolateRight: "clamp",
                }),
              }}
            >
              <div
                style={{
                  display: "flex",
                  justifyContent: "space-between",
                  fontFamily: monoFont,
                  fontSize: 26,
                  color: "#8E95A5",
                  marginBottom: 14,
                }}
              >
                <span>RUSTDESK (RUST + FLUTTER)</span>
                <span>~60 MB BIN  ·  250 MiB RAM</span>
              </div>
              <div
                style={{
                  height: 30,
                  width: 1080,
                  backgroundColor: "rgba(255,255,255,0.05)",
                }}
              >
                <div
                  style={{
                    height: "100%",
                    width: rustBarW,
                    backgroundColor: "#333947",
                  }}
                />
              </div>
            </div>

            {/* Row 2: AnyDesk */}
            <div
              style={{
                opacity: interpolate(frame, [20, 34], [0, 1], {
                  extrapolateLeft: "clamp",
                  extrapolateRight: "clamp",
                }),
              }}
            >
              <div
                style={{
                  display: "flex",
                  justifyContent: "space-between",
                  fontFamily: monoFont,
                  fontSize: 26,
                  color: "#8E95A5",
                  marginBottom: 14,
                }}
              >
                <span>ANYDESK (C++ PROPRIETARY)</span>
                <span>~20 MB BIN  ·  110 MiB RAM</span>
              </div>
              <div
                style={{
                  height: 30,
                  width: 1080,
                  backgroundColor: "rgba(255,255,255,0.05)",
                }}
              >
                <div
                  style={{
                    height: "100%",
                    width: anyBarW,
                    backgroundColor: "#474E5E",
                  }}
                />
              </div>
            </div>

            {/* Row 3: BloodDesk */}
            <div
              style={{
                padding: "28px 32px",
                border: "1px solid #D9143A",
                backgroundColor: "rgba(217, 20, 58, 0.08)",
                opacity: interpolate(frame, [30, 44], [0, 1], {
                  extrapolateLeft: "clamp",
                  extrapolateRight: "clamp",
                }),
              }}
            >
              <div
                style={{
                  display: "flex",
                  justifyContent: "space-between",
                  alignItems: "center",
                  fontFamily: monoFont,
                  fontSize: 28,
                  fontWeight: 700,
                  color: "#FFFFFF",
                  marginBottom: 16,
                }}
              >
                <span style={{ color: "#FF3358" }}>BLOODDESK (PURE BLOOD)</span>
                <span>1.20 MB PORTABLE  ·  5.4 MiB RAM</span>
              </div>
              <div style={{ display: "flex", alignItems: "center", gap: 24 }}>
                <div
                  style={{
                    height: 34,
                    width: 680,
                    backgroundColor: "rgba(255,255,255,0.06)",
                    display: "flex",
                    alignItems: "center",
                  }}
                >
                  <div
                    style={{
                      height: "100%",
                      width: bloodBarW,
                      backgroundColor: "#D9143A",
                      boxShadow: "0 0 28px rgba(217,20,58,0.85)",
                    }}
                  />
                </div>
                <Interactive.Div
                  name="Efficiency Badge"
                  style={{
                    fontFamily: monoFont,
                    fontSize: 24,
                    fontWeight: 700,
                    color: "#FF3358",
                    letterSpacing: "0.08em",
                    scale: interpolate(frame, [46, 62], [0.85, 1], {
                      extrapolateLeft: "clamp",
                      extrapolateRight: "clamp",
                      easing: Easing.spring({ damping: 200 }),
                      output: "perceptual-scale",
                    }),
                    opacity: interpolate(frame, [46, 58], [0, 1], {
                      extrapolateLeft: "clamp",
                      extrapolateRight: "clamp",
                    }),
                  }}
                >
                  50× SMALLER
                </Interactive.Div>
              </div>
            </div>
          </div>

          {/* Right: Giant live memory readout */}
          <Interactive.Div
            name="Idle RAM Hero Readout"
            style={{
              width: 500,
              padding: "36px 40px",
              border: "1px solid rgba(255,255,255,0.14)",
              backgroundColor: "#111319",
              display: "flex",
              flexDirection: "column",
              gap: 20,
              translate: interpolate(frame, [26, 48], ["40px 0px", "0px 0px"], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
                easing: Easing.bezier(0.16, 1, 0.3, 1),
              }),
              opacity: interpolate(frame, [26, 44], [0, 1], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
              }),
            }}
          >
            <div
              style={{
                fontFamily: monoFont,
                fontSize: 20,
                letterSpacing: "0.18em",
                color: "#9499A6",
              }}
            >
              MEASURED IDLE RSS
            </div>
            <div
              style={{
                fontFamily: displayFont,
                fontSize: 128,
                fontWeight: 700,
                lineHeight: 0.92,
                color: "#FFFFFF",
                letterSpacing: "-0.04em",
              }}
            >
              {ramCounter.toFixed(1)}
              <span
                style={{
                  fontSize: 44,
                  color: "#D9143A",
                  marginLeft: 10,
                }}
              >
                MiB
              </span>
            </div>
            <div
              style={{
                height: 1,
                backgroundColor: "rgba(255,255,255,0.12)",
              }}
            />
            <div
              style={{
                fontFamily: monoFont,
                fontSize: 22,
                lineHeight: 1.55,
                color: "#C4C9D4",
              }}
            >
              <div>NO ELECTRON · NO FLUTTER</div>
              <div>NO GARBAGE COLLECTOR</div>
              <div style={{ color: "#10B981" }}>0 UNSAFE LINES IN CORE</div>
            </div>
          </Interactive.Div>
        </div>
      </div>
    </>
  );
};

export const FootprintDuel = Interactive.create({
  Component: FootprintDuelInner,
  layout: "absolute-fill",
  schema: {
    ...Interactive.backgroundSchema,
    headline: {
      type: "string",
      default: "1.2 MB portable.",
      description: "Comparison Headline",
    },
  },
});
