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
import {
  ArterialPulseLine,
  ArterialShockwave,
  DraftingFrame,
} from "../components/BloodOverlays";
import { displayFont, monoFont } from "../fonts";

const CMD = "$ blooddesk host --port 21118 --fps 60";

const ClosingCTAInner = ({
  repoUrl,
}: {
  readonly repoUrl: string;
}) => {
  const frame = useCurrentFrame();
  const { durationInFrames } = useVideoConfig();

  const chars = Math.floor(
    interpolate(frame, [12, 54], [0, CMD.length], {
      extrapolateLeft: "clamp",
      extrapolateRight: "clamp",
    }),
  );
  const typedCmd = CMD.slice(0, chars);
  const cursorVisible = Math.floor(frame / 8) % 2 === 0;
  const blurIn = interpolate(frame, [0, 14], [16, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });
  const chroma = interpolate(frame, [0, 10, 20], [14, 4, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });

  return (
    <>
      <CanvasImage
        src={staticFile("hero-banner.png")}
        style={{
          position: "absolute",
          inset: 0,
          width: "100%",
          height: "100%",
          objectFit: "cover",
          scale: interpolate(frame, [0, durationInFrames], [1.07, 1.0], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
            output: "perceptual-scale",
            easing: Easing.bezier(0.16, 1, 0.3, 1),
          }),
        }}
        effects={[
          zoomBlur({ amount: blurIn, center: [0.64, 0.52], samples: 16 }),
          chromaticAberration({ amount: chroma, angle: 0 }),
          vignette({ amount: 0.56, radius: 0.62, feather: 0.42, color: "#050508" }),
        ]}
      />

      <div
        style={{
          position: "absolute",
          inset: 0,
          background:
            "linear-gradient(180deg, rgba(7,7,10,0.12) 0%, rgba(7,7,10,0.16) 54%, rgba(7,7,10,0.96) 86%, rgba(7,7,10,0.99) 100%)",
        }}
      />

      <ArterialShockwave cx="63%" cy="54%" maxSize={620} />

      <DraftingFrame
        code="07 // RELEASE v0.3.0 · WRITTEN IN BLOOD"
        label="POST-QUANTUM · 4,651 FPS · WINDOWS · LINUX · ANDROID"
      />

      <div
        style={{
          position: "absolute",
          left: 116,
          right: 116,
          bottom: 66,
          display: "flex",
          flexDirection: "column",
          gap: 18,
        }}
      >
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 32 }}>
          <Interactive.Div
            name="Quickstart Command"
            style={{
              flex: 1,
              padding: "22px 30px",
              backgroundColor: "rgba(10, 11, 15, 0.95)",
              border: "1px solid #FF1E42",
              boxShadow: "0 0 28px rgba(217, 20, 58, 0.35)",
              fontFamily: monoFont,
              fontSize: 31,
              fontWeight: 500,
              color: "#F4F4F6",
              translate: interpolate(frame, [8, 28], ["0px 44px", "0px 0px"], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
                easing: Easing.bezier(0.16, 1, 0.3, 1),
              }),
              opacity: interpolate(frame, [8, 22], [0, 1], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
              }),
            }}
          >
            <span style={{ color: "#FF2247" }}>{typedCmd.slice(0, 1)}</span>
            <span>{typedCmd.slice(1)}</span>
            <span
              style={{
                display: "inline-block",
                width: 14,
                height: 30,
                backgroundColor: "#FF2247",
                verticalAlign: "middle",
                marginLeft: 6,
                opacity: cursorVisible ? 1 : 0,
              }}
            />
          </Interactive.Div>

          <Interactive.Div
            name="GitHub CTA Block"
            style={{
              padding: "20px 34px",
              backgroundColor: "#D9143A",
              boxShadow: "0 0 36px rgba(217, 20, 58, 0.65)",
              color: "#FFFFFF",
              fontFamily: displayFont,
              fontSize: 30,
              fontWeight: 700,
              scale: interpolate(frame, [26, 46], [0.88, 1], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
                easing: Easing.spring({ damping: 200 }),
                output: "perceptual-scale",
              }),
              opacity: interpolate(frame, [26, 40], [0, 1], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
              }),
            }}
          >
            {repoUrl}
          </Interactive.Div>
        </div>

        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
          <div
            style={{
              display: "flex",
              alignItems: "center",
              gap: 16,
              fontFamily: monoFont,
              fontSize: 20,
              letterSpacing: "0.12em",
              color: "rgba(244, 244, 246, 0.82)",
            }}
          >
            <CanvasImage
              src={staticFile("logo.png")}
              style={{ width: 34, height: 34, border: "1px solid rgba(255,34,71,0.7)" }}
            />
            <span>1.3 MB PORTABLE · 36.5 KB ANDROID APK · ML-KEM-768 PQC · 4,651 FPS</span>
          </div>
          <ArterialPulseLine width={320} delayFrames={16} />
        </div>
      </div>
    </>
  );
};

export const ClosingCTA = Interactive.create({
  Component: ClosingCTAInner,
  layout: "absolute-fill",
  schema: {
    ...Interactive.backgroundSchema,
    repoUrl: {
      type: "string",
      default: "github.com/Dafenxz0/blooddesk",
      description: "Repository URL",
    },
  },
});
