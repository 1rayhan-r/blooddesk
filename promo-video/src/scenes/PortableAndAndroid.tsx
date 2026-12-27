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
          scale: interpolate(frame, [0, durationInFrames], [1.0, 1.08], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
            output: "perceptual-scale",
          }),
        }}
        effects={[
          vignette({
            amount: 0.56,
            radius: 0.58,
            feather: 0.42,
            color: "#060609",
          }),
        ]}
      />

      <div
        style={{
          position: "absolute",
          inset: 0,
          background:
            "linear-gradient(90deg, rgba(7,7,11,0.95) 0%, rgba(7,7,11,0.82) 38%, rgba(7,7,11,0.08) 70%, rgba(7,7,11,0.22) 100%)",
        }}
      />

      <DraftingFrame
        code="04 // PORTABLE EXECUTABLE + ANDROID"
        label="RUN FROM USB · CONTROL FROM ANY PHONE"
      />

      <div
        style={{
          position: "absolute",
          left: 120,
          top: 196,
          width: 780,
          display: "flex",
          flexDirection: "column",
        }}
      >
        <Interactive.Div
          name="Portable Eyebrow"
          style={{
            fontFamily: monoFont,
            fontSize: 23,
            letterSpacing: "0.2em",
            color: "#FF3358",
            marginBottom: 20,
            opacity: interpolate(frame, [4, 18], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
            }),
          }}
        >
          DROP ANYWHERE · ZERO INSTALLER
        </Interactive.Div>

        <div style={{ overflow: "hidden" }}>
          <Interactive.Div
            name="Portable Headline"
            style={{
              fontFamily: displayFont,
              fontSize: 102,
              fontWeight: 700,
              lineHeight: 0.98,
              letterSpacing: "-0.03em",
              color: "#FFFFFF",
              translate: interpolate(
                frame,
                [8, 30],
                ["0px 120px", "0px 0px"],
                {
                  extrapolateLeft: "clamp",
                  extrapolateRight: "clamp",
                  easing: Easing.bezier(0.16, 1, 0.3, 1),
                },
              ),
            }}
          >
            {headline}
            <br />
            <span style={{ color: "#D9143A" }}>Android ready.</span>
          </Interactive.Div>
        </div>

        <Interactive.Div
          name="Portable Supporting Copy"
          style={{
            fontFamily: displayFont,
            fontSize: 36,
            lineHeight: 1.35,
            color: "rgba(244, 244, 246, 0.86)",
            marginTop: 26,
            maxWidth: 700,
            opacity: interpolate(frame, [20, 38], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
            }),
            translate: interpolate(frame, [20, 40], ["0px 22px", "0px 0px"], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
              easing: Easing.bezier(0.16, 1, 0.3, 1),
            }),
          }}
        >
          1.2 MB portable Windows host on any USB stick. Native{" "}
          <strong style={{ color: "#FF3358" }}>28.5 KB signed Android APK</strong>{" "}
          with TCP_NODELAY and 139 µs C zlib dirty-tile decode.
        </Interactive.Div>

        <Interactive.Div
          name="Portable Badges"
          style={{
            display: "flex",
            flexWrap: "wrap",
            gap: 16,
            marginTop: 40,
            fontFamily: monoFont,
            fontSize: 21,
            letterSpacing: "0.08em",
            color: "#F4F4F6",
            opacity: interpolate(frame, [34, 52], [0, 1], {
              extrapolateLeft: "clamp",
              extrapolateRight: "clamp",
            }),
          }}
        >
          <span
            style={{
              padding: "10px 18px",
              border: "1px solid #D9143A",
              backgroundColor: "rgba(217, 20, 58, 0.16)",
            }}
          >
            28.5 KB ANDROID APK
          </span>
          <span
            style={{
              padding: "10px 18px",
              border: "1px solid rgba(255,255,255,0.2)",
              backgroundColor: "rgba(14,16,22,0.86)",
            }}
          >
            139 µs C ZLIB
          </span>
          <span
            style={{
              padding: "10px 18px",
              border: "1px solid rgba(255,255,255,0.2)",
              backgroundColor: "rgba(14,16,22,0.86)",
            }}
          >
            1.2 MB USB .EXE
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
      default: "USB portable.",
      description: "Headline",
    },
  },
});
