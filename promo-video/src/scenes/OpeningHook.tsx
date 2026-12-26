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

const OpeningHookInner = ({
  subtitle,
}: {
  readonly subtitle: string;
}) => {
  const frame = useCurrentFrame();
  const { durationInFrames } = useVideoConfig();

  const ruleScaleY = interpolate(frame, [4, 28], [0, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
  });

  return (
    <>
      <CanvasImage
        src={staticFile("prism-backdrop.jpg")}
        style={{
          position: "absolute",
          inset: 0,
          width: "100%",
          height: "100%",
          objectFit: "cover",
          scale: interpolate(frame, [0, durationInFrames], [1.03, 1.11], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
            output: "perceptual-scale",
          }),
        }}
        effects={[
          vignette({
            amount: 0.62,
            radius: 0.56,
            feather: 0.44,
            color: "#060609",
          }),
        ]}
      />

      {/* Left darkroom contrast scrim */}
      <div
        style={{
          position: "absolute",
          inset: 0,
          background:
            "linear-gradient(90deg, rgba(8,8,12,0.92) 0%, rgba(8,8,12,0.72) 48%, rgba(8,8,12,0.12) 100%)",
        }}
      />

      <DraftingFrame
        code="01 // WRITTEN IN BLOOD v0.0.24"
        label="BDK1 SPEC // ARTERIAL ENGINE"
      />

      {/* Left architectural crimson guide rail */}
      <div
        style={{
          position: "absolute",
          left: 120,
          top: 236,
          width: 4,
          height: 520,
          backgroundColor: "#D9143A",
          transformOrigin: "top center",
          scale: `1 ${ruleScaleY}`,
        }}
      />

      {/* Hero Typography Stack */}
      <div
        style={{
          position: "absolute",
          left: 162,
          top: 244,
          width: 1120,
          display: "flex",
          flexDirection: "column",
        }}
      >
        <Interactive.Div
          name="Blood Eyebrow"
          style={{
            fontFamily: monoFont,
            fontSize: 24,
            fontWeight: 600,
            letterSpacing: "0.22em",
            color: "#FF2A4E",
            marginBottom: 24,
            opacity: interpolate(frame, [6, 22], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
              easing: Easing.bezier(0.16, 1, 0.3, 1),
            }),
            translate: interpolate(frame, [6, 24], ["0px 18px", "0px 0px"], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
              easing: Easing.bezier(0.16, 1, 0.3, 1),
            }),
          }}
        >
          PURE BLOOD LANGUAGE · ZERO GC · ZERO UNSAFE
        </Interactive.Div>

        {/* Masked kinetic brand reveal */}
        <div style={{ overflow: "hidden", paddingBottom: 8 }}>
          <Interactive.Div
            name="BloodDesk Hero Wordmark"
            style={{
              fontFamily: displayFont,
              fontSize: 156,
              fontWeight: 700,
              lineHeight: 0.94,
              letterSpacing: "-0.04em",
              color: "#F4F4F6",
              translate: interpolate(
                frame,
                [10, 34],
                ["0px 160px", "0px 0px"],
                {
                  extrapolateLeft: "clamp",
                  extrapolateRight: "clamp",
                  easing: Easing.bezier(0.16, 1, 0.3, 1),
                },
              ),
            }}
          >
            <span style={{ color: "#D9143A" }}>BLOOD</span>
            <span>DESK</span>
          </Interactive.Div>
        </div>

        <Interactive.Div
          name="Hero Tagline"
          style={{
            fontFamily: displayFont,
            fontSize: 48,
            fontWeight: 400,
            lineHeight: 1.24,
            color: "rgba(244, 244, 246, 0.86)",
            marginTop: 26,
            maxWidth: 880,
            opacity: interpolate(frame, [24, 42], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
              easing: Easing.bezier(0.16, 1, 0.3, 1),
            }),
            translate: interpolate(frame, [24, 44], ["0px 26px", "0px 0px"], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
              easing: Easing.bezier(0.16, 1, 0.3, 1),
            }),
          }}
        >
          {subtitle}
        </Interactive.Div>

        {/* Arterial heartbeat line */}
        <div style={{ marginTop: 34 }}>
          <ArterialPulseLine width={740} delayFrames={22} />
        </div>

        {/* Technical registration pills */}
        <Interactive.Div
          name="Hero Spec Strip"
          style={{
            display: "flex",
            gap: 24,
            marginTop: 26,
            fontFamily: monoFont,
            fontSize: 22,
            letterSpacing: "0.08em",
            color: "rgba(244, 244, 246, 0.78)",
            opacity: interpolate(frame, [38, 56], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
            }),
            translate: interpolate(frame, [38, 56], ["0px 16px", "0px 0px"], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
              easing: Easing.bezier(0.16, 1, 0.3, 1),
            }),
          }}
        >
          <span
            style={{
              padding: "10px 18px",
              border: "1px solid rgba(217, 20, 58, 0.65)",
              backgroundColor: "rgba(217, 20, 58, 0.14)",
              color: "#FFFFFF",
            }}
          >
            1.2 MB PORTABLE
          </span>
          <span
            style={{
              padding: "10px 18px",
              border: "1px solid rgba(255, 255, 255, 0.18)",
              backgroundColor: "rgba(19, 21, 27, 0.78)",
            }}
          >
            5.4 MiB RAM
          </span>
          <span
            style={{
              padding: "10px 18px",
              border: "1px solid rgba(255, 255, 255, 0.18)",
              backgroundColor: "rgba(19, 21, 27, 0.78)",
            }}
          >
            1.70 ms ENCODE
          </span>
        </Interactive.Div>
      </div>
    </>
  );
};

export const OpeningHook = Interactive.create({
  Component: OpeningHookInner,
  layout: "absolute-fill",
  schema: {
    ...Interactive.backgroundSchema,
    subtitle: {
      type: "string",
      default: "Remote desktop stripped to bare metal. Arterial latency.",
      description: "Opening Tagline",
    },
  },
});
