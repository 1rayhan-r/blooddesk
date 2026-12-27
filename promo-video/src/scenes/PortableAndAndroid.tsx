import { chromaticAberration } from "@remotion/effects/chromatic-aberration";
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

const PortableAndAndroidInner = ({
  headline,
}: {
  readonly headline: string;
}) => {
  const frame = useCurrentFrame();
  const { durationInFrames } = useVideoConfig();

  const chroma = interpolate(frame, [0, 10, 20], [12, 3, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });

  return (
    <>
      <CanvasImage
        src={staticFile("android-mobile.jpg")}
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
          chromaticAberration({ amount: chroma, angle: 0 }),
          vignette({ amount: 0.56, radius: 0.58, feather: 0.42, color: "#060609" }),
        ]}
      />

      <div
        style={{
          position: "absolute",
          inset: 0,
          background:
            "linear-gradient(90deg, rgba(7,7,11,0.96) 0%, rgba(7,7,11,0.84) 40%, rgba(7,7,11,0.08) 72%, rgba(7,7,11,0.22) 100%)",
        }}
      />

      <DraftingFrame
        code="05 // WINDOWS · LINUX CLI · VERTICAL ANDROID"
        label="QR PAIRING · SAVED DEVICES · RUSTDESK KEY COMBOS"
      />

      <div
        style={{
          position: "absolute",
          left: 116,
          top: 168,
          width: 820,
          display: "flex",
          flexDirection: "column",
        }}
      >
        <Interactive.Div
          name="Portable Eyebrow"
          style={{
            fontFamily: monoFont,
            fontSize: 22,
            letterSpacing: "0.2em",
            color: "#FF2247",
            marginBottom: 18,
          }}
        >
          SCAN TERMINAL QR · ZERO IP TYPING
        </Interactive.Div>

        <div style={{ overflow: "hidden" }}>
          <Interactive.Div
            name="Portable Headline"
            style={{
              fontFamily: displayFont,
              fontSize: 98,
              fontWeight: 700,
              lineHeight: 0.98,
              letterSpacing: "-0.03em",
              color: "#FFFFFF",
              translate: interpolate(frame, [6, 26], ["0px 120px", "0px 0px"], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
                easing: Easing.bezier(0.16, 1, 0.3, 1),
              }),
            }}
          >
            {headline}
            <br />
            <span style={{ color: "#FF1E42" }}>36.5 KB Android.</span>
          </Interactive.Div>
        </div>

        <Interactive.Div
          name="Portable Supporting Copy"
          style={{
            fontFamily: displayFont,
            fontSize: 34,
            lineHeight: 1.35,
            color: "rgba(244, 244, 246, 0.88)",
            marginTop: 24,
            maxWidth: 720,
            opacity: interpolate(frame, [18, 34], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
            }),
          }}
        >
          Portable Windows &amp; Linux CLI host prints a live terminal QR. Scan
          on vertical Android for 1-tap saved devices, pinch-zoom, and sticky{" "}
          <strong style={{ color: "#FF3358" }}>Ctrl · Alt · Win · Alt+Tab</strong>{" "}
          combos.
        </Interactive.Div>

        <Interactive.Div
          name="Portable Badges"
          style={{
            display: "flex",
            flexWrap: "wrap",
            gap: 14,
            marginTop: 34,
            fontFamily: monoFont,
            fontSize: 20,
            letterSpacing: "0.08em",
            color: "#F4F4F6",
            opacity: interpolate(frame, [30, 46], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
            }),
          }}
        >
          <span style={{ padding: "10px 18px", border: "1px solid #FF1E42", backgroundColor: "rgba(217,20,58,0.22)" }}>
            1,000× SMALLER APK
          </span>
          <span style={{ padding: "10px 18px", border: "1px solid rgba(255,255,255,0.22)", backgroundColor: "rgba(14,16,22,0.88)" }}>
            WIN + LINUX CLI
          </span>
          <span style={{ padding: "10px 18px", border: "1px solid rgba(255,255,255,0.22)", backgroundColor: "rgba(14,16,22,0.88)" }}>
            QR + SAVED DEVICES
          </span>
        </Interactive.Div>
      </div>
    </>
  );
};

export const PortableAndAndroid = Interactive.create({
  Component: PortableAndAndroidInner,
  layout: "absolute-fill",
  schema: {
    ...Interactive.backgroundSchema,
    headline: {
      type: "string",
      default: "Win & Linux CLI.",
      description: "Headline",
    },
  },
});
