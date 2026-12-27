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
import { ArterialPulseLine, DraftingFrame } from "../components/BloodOverlays";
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
    interpolate(frame, [16, 62], [0, CMD.length], {
      extrapolateLeft: "clamp",
      extrapolateRight: "clamp",
    }),
  );
  const typedCmd = CMD.slice(0, chars);
  const cursorVisible = Math.floor(frame / 10) % 2 === 0;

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
          scale: interpolate(frame, [0, durationInFrames], [1.05, 1.0], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
            output: "perceptual-scale",
            easing: Easing.bezier(0.16, 1, 0.3, 1),
          }),
        }}
        effects={[
          vignette({
            amount: 0.56,
            radius: 0.62,
            feather: 0.42,
            color: "#060609",
          }),
        ]}
      />

      {/* Bottom cinematic scrim for clean CTA readability */}
      <div
        style={{
          position: "absolute",
          inset: 0,
          background:
            "linear-gradient(180deg, rgba(8,8,12,0.12) 0%, rgba(8,8,12,0.18) 54%, rgba(8,8,12,0.95) 86%, rgba(8,8,12,0.99) 100%)",
        }}
      />

      <DraftingFrame
        code="06 // OPEN SOURCE RELEASE v0.1.0"
        label="PORTABLE · ANDROID · ULTRA-LOW LATENCY"
      />

      {/* Bottom Launch Bar */}
      <div
        style={{
          position: "absolute",
          left: 120,
          right: 120,
          bottom: 72,
          display: "flex",
          flexDirection: "column",
          gap: 20,
        }}
      >
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 36 }}>
          {/* Command bar */}
          <Interactive.Div
            name="Quickstart Command"
            style={{
              flex: 1,
              padding: "22px 32px",
              backgroundColor: "rgba(11, 12, 16, 0.94)",
              border: "1px solid #D9143A",
              fontFamily: monoFont,
              fontSize: 32,
              fontWeight: 500,
              color: "#F4F4F6",
              letterSpacing: "0.02em",
              translate: interpolate(frame, [10, 32], ["0px 44px", "0px 0px"], {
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
            <span style={{ color: "#FF3358" }}>{typedCmd.slice(0, 1)}</span>
            <span>{typedCmd.slice(1)}</span>
            <span
              style={{
                display: "inline-block",
                width: 14,
                height: 30,
                backgroundColor: "#FF3358",
                verticalAlign: "middle",
                marginLeft: 6,
                opacity: cursorVisible ? 1 : 0,
              }}
            />
          </Interactive.Div>

          {/* GitHub CTA */}
          <Interactive.Div
            name="GitHub CTA Block"
            style={{
              padding: "20px 34px",
              backgroundColor: "#D9143A",
              color: "#FFFFFF",
              fontFamily: displayFont,
              fontSize: 30,
              fontWeight: 700,
              letterSpacing: "0.02em",
              scale: interpolate(frame, [30, 50], [0.9, 1], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
                easing: Easing.spring({ damping: 200 }),
                output: "perceptual-scale",
              }),
              opacity: interpolate(frame, [30, 44], [0, 1], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
              }),
            }}
          >
            {repoUrl}
          </Interactive.Div>
        </div>

        <div
          style={{
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
          }}
        >
          <div
            style={{
              display: "flex",
              alignItems: "center",
              gap: 16,
              fontFamily: monoFont,
              fontSize: 21,
              letterSpacing: "0.12em",
              color: "rgba(244, 244, 246, 0.78)",
            }}
          >
            <CanvasImage
              src={staticFile("logo.png")}
              style={{ width: 34, height: 34, border: "1px solid rgba(217,20,58,0.6)" }}
            />
            <span>1.2 MB PORTABLE .EXE · 28.5 KB ANDROID APK · 5.4 MiB RAM · WRITTEN IN BLOOD</span>
          </div>
          <ArterialPulseLine width={320} delayFrames={20} />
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
