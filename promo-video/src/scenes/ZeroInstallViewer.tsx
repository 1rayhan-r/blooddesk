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

const ZeroInstallViewerInner = ({
  headline,
}: {
  readonly headline: string;
}) => {
  const frame = useCurrentFrame();
  const { durationInFrames } = useVideoConfig();

  return (
    <>
      <CanvasImage
        src={staticFile("web-viewer-preview.png")}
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
          vignette({
            amount: 0.58,
            radius: 0.6,
            feather: 0.4,
            color: "#060609",
          }),
        ]}
      />

      <div
        style={{
          position: "absolute",
          inset: 0,
          background:
            "linear-gradient(180deg, rgba(7,7,11,0.22) 0%, rgba(7,7,11,0.08) 45%, rgba(7,7,11,0.92) 86%, rgba(7,7,11,0.98) 100%)",
        }}
      />

      <DraftingFrame
        code="04B // EMBEDDED ZERO-INSTALL VIEWER"
        label="HTML5 CANVAS + NATIVE DECOMPRESSIONSTREAM"
      />

      {/* Sharp architectural bottom-left caption slab */}
      <Interactive.Div
        name="Viewer Editorial Slab"
        style={{
          position: "absolute",
          left: 96,
          right: 96,
          bottom: 66,
          padding: "30px 40px",
          backgroundColor: "rgba(9, 9, 13, 0.92)",
          borderLeft: "5px solid #D9143A",
          borderTop: "1px solid rgba(255,255,255,0.12)",
          borderRight: "1px solid rgba(255,255,255,0.12)",
          borderBottom: "1px solid rgba(255,255,255,0.12)",
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          gap: 48,
          translate: interpolate(frame, [10, 32], ["0px 64px", "0px 0px"], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
            easing: Easing.bezier(0.16, 1, 0.3, 1),
          }),
          opacity: interpolate(frame, [10, 26], [0, 1], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
          }),
        }}
      >
        <div>
          <div
            style={{
              fontFamily: displayFont,
              fontSize: 60,
              fontWeight: 700,
              letterSpacing: "-0.02em",
              color: "#FFFFFF",
              lineHeight: 1.05,
            }}
          >
            {headline}
          </div>
          <div
            style={{
              fontFamily: displayFont,
              fontSize: 30,
              color: "rgba(244, 244, 246, 0.78)",
              marginTop: 10,
            }}
          >
            Embedded straight inside the 1.2 MB binary — zero JS frameworks,
            zero CDNs.
          </div>
        </div>

        <div
          style={{
            display: "flex",
            flexDirection: "column",
            gap: 10,
            fontFamily: monoFont,
            fontSize: 21,
            color: "#D1D5DB",
            minWidth: 420,
          }}
        >
          <div>
            <span style={{ color: "#10B981" }}>●</span> RFC 6455 WEBSOCKET +
            SENDINPUT
          </div>
          <div>
            <span style={{ color: "#FF3358" }}>●</span> WIN32 PERSISTENT DIB
            CAPTURE
          </div>
          <div>
            <span style={{ color: "#FF3358" }}>●</span> 3-ATTEMPT PIN LOCKOUT
            PROVED
          </div>
        </div>
      </Interactive.Div>
    </>
  );
};

export const ZeroInstallViewer = Interactive.create({
  Component: ZeroInstallViewerInner,
  layout: "absolute-fill",
  schema: {
    ...Interactive.backgroundSchema,
    headline: {
      type: "string",
      default: "Open a tab. Take control.",
      description: "Viewer Headline",
    },
  },
});
