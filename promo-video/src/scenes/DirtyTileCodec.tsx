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
import { displayFont, monoFont } from "../fonts";

const DirtyTileCodecInner = ({
  headline,
}: {
  readonly headline: string;
}) => {
  const frame = useCurrentFrame();
  const { durationInFrames } = useVideoConfig();

  const fpsVal = Math.round(
    interpolate(frame, [10, 42], [60, 587], {
      extrapolateLeft: "clamp",
      extrapolateRight: "clamp",
      easing: Easing.bezier(0.16, 1, 0.3, 1),
    }),
  );

  const reticleOpacity = interpolate(frame, [24, 38], [0, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });
  const reticleScale = interpolate(frame, [24, 48], [1.28, 1], {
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
          scale: interpolate(frame, [0, durationInFrames], [1.0, 1.09], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
            output: "perceptual-scale",
          }),
        }}
        effects={[
          vignette({
            amount: 0.6,
            radius: 0.55,
            feather: 0.45,
            color: "#060609",
          }),
        ]}
      />

      <div
        style={{
          position: "absolute",
          inset: 0,
          background:
            "linear-gradient(90deg, rgba(7,7,11,0.95) 0%, rgba(7,7,11,0.82) 44%, rgba(7,7,11,0.14) 76%, rgba(7,7,11,0.35) 100%)",
        }}
      />

      <DraftingFrame
        code="03 // 64×64 DIRTY-TILE DIFFERENTIAL CODEC"
        label="ULTRA-LOW LATENCY PIPELINE"
      />

      {/* Precision targeting reticle framing the 4 crimson ruby tiles */}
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
        <div
          style={{
            position: "absolute",
            inset: 0,
            border: "1px dashed rgba(255, 51, 88, 0.55)",
          }}
        />
        <div
          style={{
            position: "absolute",
            top: -34,
            right: 0,
            fontFamily: monoFont,
            fontSize: 20,
            letterSpacing: "0.14em",
            color: "#FF3358",
            backgroundColor: "rgba(9, 9, 12, 0.85)",
            padding: "4px 12px",
            border: "1px solid rgba(217, 20, 58, 0.7)",
          }}
        >
          4 DIRTY TILES · 575 B WIRE
        </div>
      </div>

      {/* Left Kinetic Speed Showcase */}
      <div
        style={{
          position: "absolute",
          left: 120,
          top: 168,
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
            color: "#FF3358",
            marginBottom: 18,
            opacity: interpolate(frame, [4, 18], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
            }),
          }}
        >
          {headline}
        </Interactive.Div>

        <Interactive.Div
          name="587 FPS Counter"
          style={{
            fontFamily: displayFont,
            fontSize: 160,
            fontWeight: 700,
            lineHeight: 0.92,
            letterSpacing: "-0.04em",
            color: "#FFFFFF",
            translate: interpolate(frame, [8, 30], ["0px 60px", "0px 0px"], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
              easing: Easing.bezier(0.16, 1, 0.3, 1),
            }),
          }}
        >
          {fpsVal}
          <span style={{ color: "#D9143A", fontSize: 82, marginLeft: 16 }}>
            FPS
          </span>
        </Interactive.Div>

        <Interactive.Div
          name="Latency Subhead"
          style={{
            fontFamily: displayFont,
            fontSize: 44,
            fontWeight: 500,
            color: "#E5E7EB",
            marginTop: 22,
            opacity: interpolate(frame, [18, 34], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
            }),
          }}
        >
          1.70 ms encode · 15 µs decode on 1080p.
        </Interactive.Div>

        {/* Staggered 3 engineering specs */}
        <div
          style={{
            marginTop: 46,
            display: "flex",
            flexDirection: "column",
            gap: 20,
          }}
        >
          <Interactive.Div
            name="Metric Row 1"
            style={{
              borderLeft: "4px solid #D9143A",
              paddingLeft: 24,
              fontFamily: monoFont,
              fontSize: 27,
              color: "#F4F4F6",
              opacity: interpolate(frame, [28, 42], [0, 1], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
              }),
              translate: interpolate(frame, [28, 44], ["-28px 0px", "0px 0px"], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
                easing: Easing.bezier(0.16, 1, 0.3, 1),
              }),
            }}
          >
            <strong style={{ color: "#FF3358" }}>4B SOLID-RLE</strong> — 4,096×
            flat-UI compression
          </Interactive.Div>

          <Interactive.Div
            name="Metric Row 2"
            style={{
              borderLeft: "4px solid #D9143A",
              paddingLeft: 24,
              fontFamily: monoFont,
              fontSize: 27,
              color: "#F4F4F6",
              opacity: interpolate(frame, [36, 50], [0, 1], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
              }),
              translate: interpolate(frame, [36, 52], ["-28px 0px", "0px 0px"], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
                easing: Easing.bezier(0.16, 1, 0.3, 1),
              }),
            }}
          >
            <strong style={{ color: "#FF3358" }}>10 KB/s LIVE</strong> — 448 B
            real 3440×1440 deltas
          </Interactive.Div>

          <Interactive.Div
            name="Metric Row 3"
            style={{
              borderLeft: "4px solid #D9143A",
              paddingLeft: 24,
              fontFamily: monoFont,
              fontSize: 27,
              color: "#F4F4F6",
              opacity: interpolate(frame, [44, 58], [0, 1], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
              }),
              translate: interpolate(frame, [44, 60], ["-28px 0px", "0px 0px"], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
                easing: Easing.bezier(0.16, 1, 0.3, 1),
              }),
            }}
          >
            <strong style={{ color: "#FF3358" }}>ZSTD + DEFLATERAW</strong> —
            native browser decode
          </Interactive.Div>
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
