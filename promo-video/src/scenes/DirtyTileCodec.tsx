import { chromaticAberration } from "@remotion/effects/chromatic-aberration";
import { vignette } from "@remotion/effects/vignette";
import { zoomBlur } from "@remotion/effects/zoom-blur";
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
import { displayFont, monoFont } from "../fonts";

const DirtyTileCodecInner = ({
  headline,
}: {
  readonly headline: string;
}) => {
  const frame = useCurrentFrame();
  const { durationInFrames } = useVideoConfig();

  const fpsVal = Math.round(
    interpolate(frame, [6, 36], [587, 4651], {
      extrapolateLeft: "clamp",
      extrapolateRight: "clamp",
      easing: Easing.bezier(0.16, 1, 0.3, 1),
    }),
  );

  const blurAmt = interpolate(frame, [0, 14], [18, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
  });
  const chromaAmt = interpolate(frame, [0, 10, 22, 28, 36], [14, 0, 0, 10, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });
  const scanY = interpolate(frame, [10, 95], [260, 740], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });
  const reticleOpacity = interpolate(frame, [20, 32], [0, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });
  const reticleScale = interpolate(frame, [20, 42], [1.24, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.spring({ damping: 200 }),
    output: "perceptual-scale",
  });

  return (
    <>
      <CanvasImage
        src={staticFile("tile-matrix.jpg")}
        style={{
          position: "absolute",
          inset: 0,
          width: "100%",
          height: "100%",
          objectFit: "cover",
          scale: interpolate(frame, [0, durationInFrames], [1.02, 1.1], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
            output: "perceptual-scale",
          }),
        }}
        effects={[
          zoomBlur({ amount: blurAmt, center: [0.68, 0.5], samples: 16 }),
          chromaticAberration({ amount: chromaAmt, angle: 0 }),
          vignette({ amount: 0.62, radius: 0.55, feather: 0.45, color: "#050508" }),
        ]}
      />

      <div
        style={{
          position: "absolute",
          inset: 0,
          background:
            "linear-gradient(90deg, rgba(7,7,11,0.96) 0%, rgba(7,7,11,0.82) 44%, rgba(7,7,11,0.12) 76%, rgba(7,7,11,0.34) 100%)",
        }}
      />

      <DraftingFrame
        code="03 // 64×64 SIMD DIRTY-TILE ENGINE"
        label="DXGI GPU CAPTURE · BIT-EXACT MEMCMP"
      />

      {/* Precision targeting reticle + crimson laser scan line */}
      <div
        style={{
          position: "absolute",
          right: 170,
          top: 256,
          width: 610,
          height: 496,
          opacity: reticleOpacity,
          scale: `${reticleScale}`,
          pointerEvents: "none",
        }}
      >
        <div style={{ position: "absolute", inset: 0, border: "1px dashed rgba(255, 34, 71, 0.72)" }} />
        <div
          style={{
            position: "absolute",
            left: 0,
            right: 0,
            top: Math.max(0, Math.min(490, scanY - 256)),
            height: 2,
            backgroundColor: "#FF2247",
            boxShadow: "0 0 18px rgba(255, 34, 71, 0.95)",
          }}
        />
        <div
          style={{
            position: "absolute",
            top: -36,
            right: 0,
            fontFamily: monoFont,
            fontSize: 20,
            letterSpacing: "0.14em",
            color: "#FF3358",
            backgroundColor: "rgba(9, 9, 12, 0.9)",
            padding: "4px 14px",
            border: "1px solid rgba(255, 34, 71, 0.8)",
          }}
        >
          4 DIRTY TILES · 215 µs ENCODE
        </div>
      </div>

      <div
        style={{
          position: "absolute",
          left: 118,
          top: 162,
          width: 900,
          display: "flex",
          flexDirection: "column",
        }}
      >
        <Interactive.Div
          name="Codec Eyebrow"
          style={{
            fontFamily: monoFont,
            fontSize: 24,
            letterSpacing: "0.2em",
            color: "#FF2247",
            marginBottom: 16,
          }}
        >
          {headline}
        </Interactive.Div>

        <Interactive.Div
          name="4651 FPS Counter"
          style={{
            fontFamily: displayFont,
            fontSize: 156,
            fontWeight: 700,
            lineHeight: 0.92,
            letterSpacing: "-0.04em",
            color: "#FFFFFF",
            translate: interpolate(frame, [6, 26], ["0px 60px", "0px 0px"], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
              easing: Easing.bezier(0.16, 1, 0.3, 1),
            }),
          }}
        >
          {fpsVal.toLocaleString("en-US")}
          <span style={{ color: "#FF1E42", fontSize: 78, marginLeft: 16 }}>
            FPS
          </span>
        </Interactive.Div>

        <Interactive.Div
          name="Latency Subhead"
          style={{
            fontFamily: displayFont,
            fontSize: 42,
            fontWeight: 500,
            color: "#E5E7EB",
            marginTop: 22,
          }}
        >
          0.21 ms encode · 0.015 ms decode · 79 FPS real 5MP DXGI.
        </Interactive.Div>

        <div style={{ marginTop: 42, display: "flex", flexDirection: "column", gap: 18 }}>
          <div style={{ borderLeft: "4px solid #FF1E42", paddingLeft: 24, fontFamily: monoFont, fontSize: 26, color: "#F4F4F6" }}>
            <strong style={{ color: "#FF3358" }}>AVX2 MEMCMP BAND-SKIP</strong> — 0 hash collisions
          </div>
          <div style={{ borderLeft: "4px solid #FF1E42", paddingLeft: 24, fontFamily: monoFont, fontSize: 26, color: "#F4F4F6" }}>
            <strong style={{ color: "#FF3358" }}>DXGI GPU DUPLICATION</strong> — 0-copy idle desktop
          </div>
          <div style={{ borderLeft: "4px solid #FF1E42", paddingLeft: 24, fontFamily: monoFont, fontSize: 26, color: "#F4F4F6" }}>
            <strong style={{ color: "#FF3358" }}>4B SOLID-RLE + ZSTD + DEFLATERAW</strong> — 26,144× ratio
          </div>
        </div>
      </div>
    </>
  );
};

export const DirtyTileCodec = Interactive.create({
  Component: DirtyTileCodecInner,
  layout: "absolute-fill",
  schema: {
    ...Interactive.backgroundSchema,
    headline: {
      type: "string",
      default: "ONLY PIXELS THAT MOVE",
      description: "Codec Eyebrow",
    },
  },
});
