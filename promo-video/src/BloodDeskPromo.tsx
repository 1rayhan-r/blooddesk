import { Audio } from "@remotion/media";
import {
  linearTiming,
  springTiming,
  TransitionSeries,
} from "@remotion/transitions";
import { fade } from "@remotion/transitions/fade";
import { slide } from "@remotion/transitions/slide";
import { wipe } from "@remotion/transitions/wipe";
import { staticFile, Track } from "remotion";
import { CrimsonLightLeak } from "./components/BloodOverlays";
import { ArchitectureVerified } from "./scenes/ArchitectureVerified";
import { ClosingCTA } from "./scenes/ClosingCTA";
import { DirtyTileCodec } from "./scenes/DirtyTileCodec";
import { OpeningHook } from "./scenes/OpeningHook";
import { PortableAndAndroid } from "./scenes/PortableAndAndroid";
import { PostQuantumSecurity } from "./scenes/PostQuantumSecurity";
import { SpeedTelemetry } from "./scenes/SpeedTelemetry";

export const BloodDeskPromo = () => {
  return (
    <>
      <TransitionSeries>
        <TransitionSeries.Sequence name="Opening Hook" durationInFrames={110}>
          <OpeningHook
            name="Opening Hook Scene"
            subtitle="4,651 FPS dirty-tile engine. Post-quantum secured. Pure Blood."
            style={{ backgroundColor: "#08080B" }}
          />
        </TransitionSeries.Sequence>

        <TransitionSeries.Transition
          presentation={wipe({ direction: "from-right" })}
          timing={springTiming({ config: { damping: 200 }, durationInFrames: 15 })}
        />

        <TransitionSeries.Sequence name="Speed Telemetry" durationInFrames={125}>
          <SpeedTelemetry
            name="Speed Telemetry Matrix"
            style={{ backgroundColor: "#08080B" }}
          />
        </TransitionSeries.Sequence>

        <TransitionSeries.Overlay durationInFrames={20}>
          <CrimsonLightLeak name="Crimson Cut Leak 1" />
        </TransitionSeries.Overlay>

        <TransitionSeries.Sequence name="Dirty-Tile Codec" durationInFrames={115}>
          <DirtyTileCodec
            name="Dirty-Tile Speed Scene"
            headline="ONLY PIXELS THAT MOVE"
            style={{ backgroundColor: "#08080B" }}
          />
        </TransitionSeries.Sequence>

        <TransitionSeries.Transition
          presentation={slide({ direction: "from-right" })}
          timing={springTiming({ config: { damping: 200 }, durationInFrames: 15 })}
        />

        <TransitionSeries.Sequence name="Post-Quantum Security" durationInFrames={120}>
          <PostQuantumSecurity
            name="Post-Quantum ML-KEM-768 Scene"
            style={{ backgroundColor: "#08080B" }}
          />
        </TransitionSeries.Sequence>

        <TransitionSeries.Overlay durationInFrames={18}>
          <CrimsonLightLeak name="Crimson Cut Leak 2" />
        </TransitionSeries.Overlay>

        <TransitionSeries.Sequence name="Portable & Android" durationInFrames={125}>
          <PortableAndAndroid
            name="Portable Android QR Scene"
            headline="Win & Linux CLI."
            style={{ backgroundColor: "#08080B" }}
          />
        </TransitionSeries.Sequence>

        <TransitionSeries.Transition
          presentation={wipe({ direction: "from-left" })}
          timing={linearTiming({ durationInFrames: 15 })}
        />

        <TransitionSeries.Sequence name="Architecture & Proof" durationInFrames={110}>
          <ArchitectureVerified
            name="Architecture Verification Scene"
            style={{ backgroundColor: "#08080B" }}
          />
        </TransitionSeries.Sequence>

        <TransitionSeries.Transition
          presentation={fade()}
          timing={linearTiming({ durationInFrames: 15 })}
        />

        <TransitionSeries.Sequence name="Closing CTA" durationInFrames={125}>
          <ClosingCTA
            name="Closing Release Scene"
            repoUrl="github.com/Dafenxz0/blooddesk"
            style={{ backgroundColor: "#08080B" }}
          />
        </TransitionSeries.Sequence>
      </TransitionSeries>

      <Track name="Music">
        <Audio
          name="128 BPM Arterial Synth OST"
          src={staticFile("sfx/blooddesk-ost.mp3")}
          durationInFrames={770}
          volume={0.72}
        />
      </Track>

      <Track name="SFX">
        <Audio name="Intro Slam" src={staticFile("sfx/shutter-modern.wav")} from={8} durationInFrames={20} volume={0.38} />
        <Audio name="Drop Wipe" src={staticFile("sfx/whoosh.wav")} from={95} durationInFrames={18} volume={0.34} />
        <Audio name="Crimson Leak 1" src={staticFile("sfx/whip.wav")} from={214} durationInFrames={24} volume={0.34} />
        <Audio name="Reticle Lock" src={staticFile("sfx/switch.wav")} from={240} durationInFrames={22} volume={0.32} />
        <Audio name="PQC Slide" src={staticFile("sfx/whoosh.wav")} from={320} durationInFrames={18} volume={0.34} />
        <Audio name="Crimson Leak 2" src={staticFile("sfx/whip.wav")} from={434} durationInFrames={24} volume={0.34} />
        <Audio name="Blueprint Wipe" src={staticFile("sfx/whoosh.wav")} from={545} durationInFrames={18} volume={0.32} />
        <Audio name="Finale Shutter" src={staticFile("sfx/shutter-modern.wav")} from={652} durationInFrames={20} volume={0.4} />
      </Track>
    </>
  );
};
