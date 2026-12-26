import { lightLeak } from "@remotion/effects/light-leak";
import type React from "react";
import {
  Easing,
  Interactive,
  interpolate,
  Solid,
  useCurrentFrame,
  useVideoConfig,
} from "remotion";
import { monoFont } from "../fonts";

const CrimsonLightLeakInner = ({
  style,
}: {
  readonly style?: React.CSSProperties;
}) => {
  const frame = useCurrentFrame();
  const { durationInFrames, height, width } = useVideoConfig();

  return (
    <Solid
      width={width}
      height={height}
      style={style}
      effects={[
        lightLeak({
          seed: 7,
          hueShift: 342,
          progress: interpolate(frame, [0, durationInFrames - 1], [0, 1], {
            extrapolateLeft: "clamp",
            extrapolateRight: "clamp",
          }),
        }),
      ]}
    />
  );
};

export const CrimsonLightLeak = Interactive.create({
  Component: CrimsonLightLeakInner,
  layout: "none",
});

export const ArterialPulseLine: React.FC<{
  readonly width?: number;
  readonly delayFrames?: number;
}> = ({ width = 760, delayFrames = 8 }) => {
  const frame = useCurrentFrame();
  const progress = interpolate(
    frame,
    [delayFrames, delayFrames + 34],
    [0, 1],
    {
      extrapolateLeft: "clamp",
      extrapolateRight: "clamp",
      easing: Easing.bezier(0.16, 1, 0.3, 1),
    },
  );
  const pathLength = 1040;
  const dashOffset = pathLength * (1 - progress);
  const pulseOpacity = interpolate(
    frame % 45,
    [0, 10, 24, 44],
    [0.55, 1, 0.65, 0.55],
    {
      extrapolateLeft: "clamp",
      extrapolateRight: "clamp",
    },
  );

  return (
    <svg
      width={width}
      height={46}
      viewBox="0 0 760 46"
      fill="none"
      style={{ overflow: "visible", opacity: pulseOpacity }}
    >
      <path
        d="M 0 26 L 195 26 L 214 26 L 226 16 L 238 35 L 252 4 L 266 42 L 279 20 L 292 26 L 520 26 L 534 26 L 544 19 L 554 32 L 564 10 L 575 38 L 585 23 L 598 26 L 760 26"
        stroke="rgba(217, 20, 58, 0.25)"
        strokeWidth={3.5}
        strokeLinecap="square"
        strokeLinejoin="miter"
        strokeDasharray={pathLength}
        strokeDashoffset={dashOffset}
      />
      <path
        d="M 0 26 L 195 26 L 214 26 L 226 16 L 238 35 L 252 4 L 266 42 L 279 20 L 292 26 L 520 26 L 534 26 L 544 19 L 554 32 L 564 10 L 575 38 L 585 23 L 598 26 L 760 26"
        stroke="#FF2247"
        strokeWidth={1.75}
        strokeLinecap="square"
        strokeLinejoin="miter"
        strokeDasharray={pathLength}
        strokeDashoffset={dashOffset}
      />
    </svg>
  );
};

export const DraftingFrame: React.FC<{
  readonly code: string;
  readonly label: string;
}> = ({ code, label }) => {
  const frame = useCurrentFrame();
  const opacity = interpolate(frame, [0, 14], [0, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });

  return (
    <div
      style={{
        position: "absolute",
        inset: 0,
        pointerEvents: "none",
        opacity,
      }}
    >
      {/* Hairline registration frame */}
      <div
        style={{
          position: "absolute",
          top: 38,
          left: 48,
          right: 48,
          bottom: 38,
          border: "1px solid rgba(255, 255, 255, 0.08)",
        }}
      />
      {/* Corner crosshairs */}
      <div
        style={{
          position: "absolute",
          top: 34,
          left: 44,
          width: 16,
          height: 16,
          borderTop: "2px solid #D9143A",
          borderLeft: "2px solid #D9143A",
        }}
      />
      <div
        style={{
          position: "absolute",
          top: 34,
          right: 44,
          width: 16,
          height: 16,
          borderTop: "2px solid #D9143A",
          borderRight: "2px solid #D9143A",
        }}
      />
      <div
        style={{
          position: "absolute",
          bottom: 34,
          left: 44,
          width: 16,
          height: 16,
          borderBottom: "2px solid #D9143A",
          borderLeft: "2px solid #D9143A",
        }}
      />
      <div
        style={{
          position: "absolute",
          bottom: 34,
          right: 44,
          width: 16,
          height: 16,
          borderBottom: "2px solid #D9143A",
          borderRight: "2px solid #D9143A",
        }}
      />
      {/* Top telemetry index */}
      <div
        style={{
          position: "absolute",
          top: 52,
          left: 72,
          right: 72,
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          fontFamily: monoFont,
          fontSize: 18,
          letterSpacing: "0.14em",
          color: "rgba(244, 244, 246, 0.62)",
        }}
      >
        <div style={{ display: "flex", alignItems: "center", gap: 14 }}>
          <span
            style={{
              display: "inline-block",
              width: 10,
              height: 10,
              backgroundColor: "#D9143A",
            }}
          />
          <span>{code}</span>
        </div>
        <span style={{ color: "rgba(244, 244, 246, 0.45)" }}>{label}</span>
      </div>
    </div>
  );
};
