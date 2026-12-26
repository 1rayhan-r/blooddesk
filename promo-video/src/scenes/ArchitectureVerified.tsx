import { vignette } from "@remotion/effects/vignette";
import {
  CanvasImage,
  Easing,
  Interactive,
  interpolate,
  staticFile,
  useCurrentFrame,
  useVideoConfig,
} from "remotion";
import { DraftingFrame } from "../components/BloodOverlays";
import { monoFont } from "../fonts";

const ArchitectureVerifiedInner = () => {
  const frame = useCurrentFrame();
  const { durationInFrames } = useVideoConfig();

  // Animated crimson signal pulse traveling across the 4 blueprint modules
  const pulseX = interpolate(frame, [16, 98], [160, 1740], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.25, 0.1, 0.25, 1),
  });
  const pulseAlpha = interpolate(frame, [14, 24, 90, 102], [0, 0.9, 0.9, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });

  return (
    <>
      <CanvasImage
        src={staticFile("architecture.png")}
        style={{
          position: "absolute",
          inset: 0,
          width: "100%",
          height: "100%",
          objectFit: "cover",
          scale: interpolate(frame, [0, durationInFrames], [1.0, 1.045], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
            output: "perceptual-scale",
          }),
        }}
        effects={[
          vignette({
            amount: 0.42,
            radius: 0.72,
            feather: 0.35,
            color: "#07070A",
          }),
        ]}
      />

      {/* Sweeping crimson optical packet trace along pipeline centerline */}
      <div
        style={{
          position: "absolute",
          top: 416,
          left: pulseX,
          width: 140,
          height: 6,
          opacity: pulseAlpha,
          background:
            "linear-gradient(90deg, rgba(217,20,58,0) 0%, #FF2A4E 70%, #FFFFFF 100%)",
          boxShadow: "0 0 24px rgba(255, 42, 78, 0.95)",
        }}
      />

      <DraftingFrame
        code="05 // END-TO-END SECURITY & FORMAL PROOF"
        label="PKG/VERIFY EXHAUSTIVE MODEL CHECK"
      />

      {/* Bottom verified throughput telemetry bar */}
      <Interactive.Div
        name="Security Telemetry Strip"
        style={{
          position: "absolute",
          left: 84,
          right: 84,
          bottom: 62,
          padding: "24px 36px",
          backgroundColor: "rgba(9, 9, 13, 0.92)",
          border: "1px solid rgba(217, 20, 58, 0.65)",
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          fontFamily: monoFont,
          translate: interpolate(frame, [20, 44], ["0px 64px", "0px 0px"], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
            easing: Easing.bezier(0.16, 1, 0.3, 1),
          }),
          opacity: interpolate(frame, [20, 38], [0, 1], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
          }),
        }}
      >
        <div>
          <div style={{ fontSize: 17, color: "#9499A6", letterSpacing: "0.14em" }}>
            CHACHA20-POLY1305 AEAD
          </div>
          <div style={{ fontSize: 34, fontWeight: 700, color: "#FFFFFF" }}>
            3,787 <span style={{ color: "#FF3358", fontSize: 24 }}>MB/s</span>
          </div>
        </div>
        <div style={{ width: 1, height: 50, backgroundColor: "rgba(255,255,255,0.14)" }} />
        <div>
          <div style={{ fontSize: 17, color: "#9499A6", letterSpacing: "0.14em" }}>
            BDK1 16B WIRE HEADER
          </div>
          <div style={{ fontSize: 34, fontWeight: 700, color: "#FFFFFF" }}>
            747M <span style={{ color: "#FF3358", fontSize: 24 }}>hdr/s · 0 allocs</span>
          </div>
        </div>
        <div style={{ width: 1, height: 50, backgroundColor: "rgba(255,255,255,0.14)" }} />
        <div>
          <div style={{ fontSize: 17, color: "#9499A6", letterSpacing: "0.14em" }}>
            RENDEZVOUS + RELAY
          </div>
          <div style={{ fontSize: 34, fontWeight: 700, color: "#FFFFFF" }}>
            hbbs+hbbr <span style={{ color: "#10B981", fontSize: 24 }}>1 BIN</span>
          </div>
        </div>
        <div style={{ width: 1, height: 50, backgroundColor: "rgba(255,255,255,0.14)" }} />
        <div>
          <div style={{ fontSize: 17, color: "#9499A6", letterSpacing: "0.14em" }}>
            FORMAL VERIFICATION
          </div>
          <div style={{ fontSize: 34, fontWeight: 700, color: "#10B981" }}>
            20/20 PROVED
          </div>
        </div>
      </Interactive.Div>
    </>
  );
};

export const ArchitectureVerified = Interactive.create({
  Component: ArchitectureVerifiedInner,
  layout: "absolute-fill",
  schema: {
    ...Interactive.backgroundSchema,
  },
});
