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
      {/* Suspended faceted ruby Blood-drop prism in titanium ring */}
      <CanvasImage
        src={staticFile("blood-drop-backdrop.jpg")}
        style={{
          position: "absolute",
          inset: 0,
          width: "100%",
          height: "100%",
          objectFit: "cover",
          scale: interpolate(frame, [0, durationInFrames], [1.03, 1.12], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
            output: "perceptual-scale",
          }),
        }}
        effects={[
          vignette({
            amount: 0.62,
            radius: 0.58,
            feather: 0.42,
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
            "linear-gradient(90deg, rgba(8,8,11,0.94) 0%, rgba(8,8,11,0.78) 46%, rgba(8,8,11,0.10) 100%)",
        }}
      />

      <DraftingFrame
        code="01 // POWERED BY THE BLOOD LANGUAGE"
        label="ZERO GC · ZERO UNSAFE · FORMALLY PROVED"
      />

      {/* Left architectural arterial crimson rail */}
      <div
        style={{
          position: "absolute",
          left: 116,
          top: 210,
          width: 4,
          height: 580,
          backgroundColor: "#D9143A",
          transformOrigin: "top center",
          scale: `1 ${ruleScaleY}`,
        }}
      />

      {/* Hero Typography + Iconic Nano Banana Logo Lockup */}
      <div
        style={{
          position: "absolute",
          left: 158,
          top: 214,
          width: 1140,
          display: "flex",
          flexDirection: "column",
        }}
      >
        {/* Official Nano Banana Ruby Drop-Grid Mark + Language Callout */}
        <Interactive.Div
          name="Blood Brand Lockup"
          style={{
            display: "flex",
            alignItems: "center",
            gap: 22,
            marginBottom: 26,
            opacity: interpolate(frame, [4, 20], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
              easing: Easing.bezier(0.16, 1, 0.3, 1),
            }),
            translate: interpolate(frame, [4, 22], ["0px 18px", "0px 0px"], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
              easing: Easing.bezier(0.16, 1, 0.3, 1),
            }),
          }}
        >
          <CanvasImage
            src={staticFile("logo.png")}
            style={{
              width: 72,
              height: 72,
              border: "1px solid rgba(255, 51, 88, 0.45)",
              scale: interpolate(frame, [4, 24], [0.88, 1], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
                easing: Easing.spring({ damping: 200 }),
                output: "perceptual-scale",
              }),
            }}
          />
          <div style={{ display: "flex", flexDirection: "column", gap: 6 }}>
            <div
              style={{
                fontFamily: monoFont,
                fontSize: 23,
                fontWeight: 700,
                letterSpacing: "0.22em",
                color: "#FF2A4E",
              }}
            >
              WRITTEN IN BLOOD v0.0.24
            </div>
            <div
              style={{
                fontFamily: monoFont,
                fontSize: 18,
                letterSpacing: "0.14em",
                color: "rgba(244, 244, 246, 0.56)",
              }}
            >
              MEMORY-SAFE SYSTEMS ENGINE · 0 UNSAFE · 0 GC
            </div>
          </div>
        </Interactive.Div>

        {/* Masked kinetic brand reveal */}
        <div style={{ overflow: "hidden", paddingBottom: 8 }}>
          <Interactive.Div
            name="BloodDesk Hero Wordmark"
            style={{
              fontFamily: displayFont,
              fontSize: 158,
              fontWeight: 700,
              lineHeight: 0.94,
              letterSpacing: "-0.04em",
              color: "#F4F4F6",
              translate: interpolate(
                frame,
                [10, 34],
                ["0px 168px", "0px 0px"],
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
            fontSize: 46,
            fontWeight: 400,
            lineHeight: 1.24,
            color: "rgba(244, 244, 246, 0.88)",
            marginTop: 22,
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
        <div style={{ marginTop: 28 }}>
          <ArterialPulseLine width={760} delayFrames={20} />
        </div>

        {/* Technical registration strip */}
        <Interactive.Div
          name="Hero Spec Strip"
          style={{
            display: "flex",
            gap: 20,
            marginTop: 22,
            fontFamily: monoFont,
            fontSize: 21,
            letterSpacing: "0.08em",
            color: "rgba(244, 244, 246, 0.84)",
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
              border: "1px solid rgba(217, 20, 58, 0.75)",
              backgroundColor: "rgba(217, 20, 58, 0.16)",
              color: "#FFFFFF",
            }}
          >
            1.2 MB PORTABLE .EXE
          </span>
          <span
            style={{
              padding: "10px 18px",
              border: "1px solid rgba(217, 20, 58, 0.45)",
              backgroundColor: "rgba(19, 21, 27, 0.82)",
              color: "#FFD4DC",
            }}
          >
            28.5 KB ANDROID APK
          </span>
          <span
            style={{
              padding: "10px 18px",
              border: "1px solid rgba(255, 255, 255, 0.18)",
              backgroundColor: "rgba(19, 21, 27, 0.82)",
            }}
          >
            5.4 MiB RAM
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
      default: "Remote desktop forged in Blood. Arterial speed, zero bloat.",
      description: "Opening Tagline",
    },
  },
});
