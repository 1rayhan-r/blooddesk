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
          seed: 11,
          hueShift: 344,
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

/** Beat-synced 128 BPM arterial pulse shockwave ring (1 beat = 14.0625 frames @ 30fps). */
export const ArterialShockwave: React.FC<{
  readonly cx?: string;
  readonly cy?: string;
  readonly maxSize?: number;
}> = ({ cx = "72%", cy = "50%", maxSize = 720 }) => {
  const frame = useCurrentFrame();
  // 128 BPM pulse cycle (~14 frames per beat, 28 frames per half-bar heartbeat)
  const phase = (frame % 28) / 28;
  const scale = interpolate(phase, [0, 0.85], [0.28, 1.0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.bezier(0.16, 1, 0.3, 1),
  });
  const opacity = interpolate(phase, [0, 0.12, 0.78, 1], [0, 0.55, 0.06, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });

  return (
    <div
      style={{
        position: "absolute",
        left: cx,
        top: cy,
        width: maxSize,
        height: maxSize,
        marginLeft: -maxSize / 2,
        marginTop: -maxSize / 2,
        borderRadius: "50%",
        border: "2px solid rgba(255, 34, 71, 0.85)",
        boxShadow: "0 0 42px rgba(217, 20, 58, 0.55), inset 0 0 32px rgba(217, 20, 58, 0.25)",
        scale: `${scale}`,
        opacity,
        pointerEvents: "none",
      }}
    />
  );
};

/** Continuous animated arterial ECG waveform synced to 128 BPM energy. */
export const ArterialPulseLine: React.FC<{
  readonly width?: number;
  readonly delayFrames?: number;
}> = ({ width = 760, delayFrames = 6 }) => {
  const frame = useCurrentFrame();
  const progress = interpolate(
    frame,
    [delayFrames, delayFrames + 26],
    [0, 1],
    {
      extrapolateLeft: "clamp",
      extrapolateRight: "clamp",
      easing: Easing.bezier(0.16, 1, 0.3, 1),
    },
  );
  const pathLength = 1080;
  const dashOffset = pathLength * (1 - progress);
  const beatGlow = interpolate(
    frame % 14,
    [0, 3, 13],
    [1, 0.68, 0.55],
    { extrapolateLeft: "clamp", extrapolateRight: "clamp" },
  );

  return (
    <svg
      width={width}
      height={48}
      viewBox="0 0 760 48"
      fill="none"
      style={{ overflow: "visible", opacity: beatGlow }}
    >
      <path
        d="M 0 26 L 145 26 L 160 26 L 172 14 L 184 37 L 198 2 L 212 45 L 226 19 L 238 26 L 440 26 L 456 26 L 468 15 L 478 35 L 490 5 L 503 43 L 516 20 L 530 26 L 760 26"
        stroke="rgba(255, 24, 64, 0.38)"
        strokeWidth={5}
        strokeLinecap="square"
        strokeLinejoin="miter"
        strokeDasharray={pathLength}
        strokeDashoffset={dashOffset}
      />
      <path
        d="M 0 26 L 145 26 L 160 26 L 172 14 L 184 37 L 198 2 L 212 45 L 226 19 L 238 26 L 440 26 L 456 26 L 468 15 L 478 35 L 490 5 L 503 43 L 516 20 L 530 26 L 760 26"
        stroke="#FF2247"
        strokeWidth={2.2}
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
  const opacity = interpolate(frame, [0, 10], [0, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });
  const beatDot = (frame % 14) < 4 ? 1 : 0.45;

  return (
    <div style={{ position: "absolute", inset: 0, pointerEvents: "none", opacity }}>
      <div
        style={{
          position: "absolute",
          top: 34,
          left: 44,
          right: 44,
          bottom: 34,
          border: "1px solid rgba(255, 255, 255, 0.08)",
        }}
      />
      <div style={{ position: "absolute", top: 30, left: 40, width: 18, height: 18, borderTop: "2px solid #FF2247", borderLeft: "2px solid #FF2247" }} />
      <div style={{ position: "absolute", top: 30, right: 40, width: 18, height: 18, borderTop: "2px solid #FF2247", borderRight: "2px solid #FF2247" }} />
      <div style={{ position: "absolute", bottom: 30, left: 40, width: 18, height: 18, borderBottom: "2px solid #FF2247", borderLeft: "2px solid #FF2247" }} />
      <div style={{ position: "absolute", bottom: 30, right: 40, width: 18, height: 18, borderBottom: "2px solid #FF2247", borderRight: "2px solid #FF2247" }} />
      <div
        style={{
          position: "absolute",
          top: 48,
          left: 68,
          right: 68,
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          fontFamily: monoFont,
          fontSize: 18,
          letterSpacing: "0.14em",
          color: "rgba(244, 244, 246, 0.68)",
        }}
      >
        <div style={{ display: "flex", alignItems: "center", gap: 14 }}>
          <span
            style={{
              display: "inline-block",
              width: 10,
              height: 10,
              backgroundColor: "#FF2247",
              boxShadow: "0 0 14px rgba(255, 34, 71, 0.9)",
              opacity: beatDot,
            }}
          />
          <span>{code}</span>
        </div>
        <span style={{ color: "rgba(244, 244, 246, 0.48)" }}>{label}</span>
      </div>
    </div>
  );
};
