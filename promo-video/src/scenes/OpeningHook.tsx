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

const OpeningHookInner = ({
  subtitle,
}: {
  readonly subtitle: string;
}) => {
  const frame = useCurrentFrame();
  const { durationInFrames } = useVideoConfig();

  const ruleScaleY = interpolate(frame, [4, 24], [0, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
  });

  // High-impact optical slam on entry + beat-synced crimson aberration hit
  const introBlur = interpolate(frame, [0, 18], [26, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
  });
  const chroma = interpolate(frame, [0, 12, 24, 56, 62, 72], [18, 4, 0, 0, 11, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });
  const crimsonFlash = interpolate(frame, [0, 8, 18], [0.42, 0.14, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });

  return (
    <>
      <CanvasImage
        src={staticFile("blood-drop-backdrop.jpg")}
        style={{
          position: "absolute",
          inset: 0,
          width: "100%",
          height: "100%",
          objectFit: "cover",
          scale: interpolate(frame, [0, durationInFrames], [1.14, 1.03], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
            easing: Easing.bezier(0.16, 1, 0.3, 1),
            output: "perceptual-scale",
          }),
        }}
        effects={[
          zoomBlur({ amount: introBlur, center: [0.74, 0.48], samples: 16 }),
          chromaticAberration({ amount: chroma, angle: 12 }),
          vignette({ amount: 0.62, radius: 0.56, feather: 0.44, color: "#050508" }),
        ]}
      />

      {/* Arterial crimson flash & left contrast scrim */}
      <div
        style={{
          position: "absolute",
          inset: 0,
          backgroundColor: "#D9143A",
          opacity: crimsonFlash,
          pointerEvents: "none",
        }}
      />
      <div
        style={{
          position: "absolute",
          inset: 0,
          background:
            "linear-gradient(90deg, rgba(7,7,10,0.95) 0%, rgba(7,7,10,0.78) 46%, rgba(7,7,10,0.08) 100%)",
        }}
      />

      {/* Concentric crimson shockwave pulsing from the suspended ruby blood droplet */}
      <ArterialShockwave cx="74%" cy="48%" maxSize={680} />

      <DraftingFrame
        code="01 // FORGED IN THE BLOOD LANGUAGE"
        label="ZERO GC · ZERO UNSAFE · POST-QUANTUM"
      />

      <div
        style={{
          position: "absolute",
          left: 114,
          top: 204,
          width: 5,
          height: 590,
          backgroundColor: "#FF1E42",
          boxShadow: "0 0 28px rgba(255, 30, 66, 0.75)",
          transformOrigin: "top center",
          scale: `1 ${ruleScaleY}`,
        }}
      />

      <div
        style={{
          position: "absolute",
          left: 158,
          top: 208,
          width: 1120,
          display: "flex",
          flexDirection: "column",
        }}
      >
        <Interactive.Div
          name="Blood Brand Lockup"
          style={{
            display: "flex",
            alignItems: "center",
            gap: 22,
            marginBottom: 24,
            opacity: interpolate(frame, [4, 18], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
            }),
            translate: interpolate(frame, [4, 20], ["0px 18px", "0px 0px"], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
              easing: Easing.bezier(0.16, 1, 0.3, 1),
            }),
          }}
        >
          <CanvasImage
            src={staticFile("logo.png")}
            style={{
              width: 76,
              height: 76,
              border: "1px solid rgba(255, 42, 78, 0.7)",
              scale: interpolate(frame, [4, 22], [0.82, 1], {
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
                fontSize: 24,
                fontWeight: 700,
                letterSpacing: "0.24em",
                color: "#FF2247",
              }}
            >
              WRITTEN IN BLOOD v0.0.24
            </div>
            <div
              style={{
                fontFamily: monoFont,
                fontSize: 18,
                letterSpacing: "0.14em",
                color: "rgba(244, 244, 246, 0.62)",
              }}
            >
              WINDOWS + LINUX CLI · 36.5 KB ANDROID APK · ML-KEM-768
            </div>
          </div>
        </Interactive.Div>

        <div style={{ overflow: "hidden", paddingBottom: 8 }}>
          <Interactive.Div
            name="BloodDesk Hero Wordmark"
            style={{
              fontFamily: displayFont,
              fontSize: 164,
              fontWeight: 700,
              lineHeight: 0.92,
              letterSpacing: "-0.04em",
              color: "#F4F4F6",
              translate: interpolate(frame, [8, 30], ["0px 175px", "0px 0px"], {
                extrapolateLeft: "clamp",
                extrapolateRight: "clamp",
                easing: Easing.bezier(0.16, 1, 0.3, 1),
              }),
            }}
          >
            <span style={{ color: "#FF1E42", textShadow: "0 0 42px rgba(217,20,58,0.6)" }}>
              BLOOD
            </span>
            <span>DESK</span>
          </Interactive.Div>
        </div>

        <Interactive.Div
          name="Hero Tagline"
          style={{
            fontFamily: displayFont,
            fontSize: 46,
            fontWeight: 500,
            lineHeight: 1.24,
            color: "rgba(244, 244, 246, 0.9)",
            marginTop: 22,
            maxWidth: 880,
            opacity: interpolate(frame, [20, 36], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
            }),
            translate: interpolate(frame, [20, 38], ["0px 24px", "0px 0px"], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
              easing: Easing.bezier(0.16, 1, 0.3, 1),
            }),
          }}
        >
          {subtitle}
        </Interactive.Div>

        <div style={{ marginTop: 26 }}>
          <ArterialPulseLine width={780} delayFrames={16} />
        </div>

        <Interactive.Div
          name="Hero Spec Strip"
          style={{
            display: "flex",
            gap: 18,
            marginTop: 20,
            fontFamily: monoFont,
            fontSize: 21,
            letterSpacing: "0.08em",
            color: "#FFFFFF",
            opacity: interpolate(frame, [32, 48], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
            }),
          }}
        >
          <span style={{ padding: "10px 18px", border: "1px solid #FF1E42", backgroundColor: "rgba(217,20,58,0.22)" }}>
            4,651 FPS CODEC
          </span>
          <span style={{ padding: "10px 18px", border: "1px solid rgba(255,42,78,0.5)", backgroundColor: "rgba(18,19,25,0.86)", color: "#FFD4DC" }}>
            ML-KEM-768 PQC
          </span>
          <span style={{ padding: "10px 18px", border: "1px solid rgba(255,255,255,0.2)", backgroundColor: "rgba(18,19,25,0.86)" }}>
            1.3 MB BIN · 36 KB APK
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
      default: "4,651 FPS dirty-tile engine. Post-quantum secured. Pure Blood.",
      description: "Opening Tagline",
    },
  },
});
