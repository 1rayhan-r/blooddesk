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
import { FootprintDuel } from "./scenes/FootprintDuel";
import { OpeningHook } from "./scenes/OpeningHook";
import { PortableAndAndroid } from "./scenes/PortableAndAndroid";
import { ZeroInstallViewer } from "./scenes/ZeroInstallViewer";

export const BloodDeskPromo = () => {
  return (
    <>
      <TransitionSeries>
        <TransitionSeries.Sequence name="Opening Hook" durationInFrames={110}>
          <OpeningHook
            name="Opening Hook Scene"
            subtitle="Remote desktop forged in Blood. Arterial speed, zero bloat."
            style={{ backgroundColor: "#09090C" }}
          />
        </TransitionSeries.Sequence>

        <TransitionSeries.Transition
          presentation={wipe({ direction: "from-right" })}
          timing={springTiming({
            config: { damping: 200 },
            durationInFrames: 15,
          })}
        />

        <TransitionSeries.Sequence name="Footprint Duel" durationInFrames={125}>
          <FootprintDuel
            name="Footprint Comparison Scene"
            headline="1.2 MB portable."
            style={{ backgroundColor: "#09090C" }}
          />
        </TransitionSeries.Sequence>

        <TransitionSeries.Overlay durationInFrames={20}>
          <CrimsonLightLeak name="Crimson Cut Leak 1" />
        </TransitionSeries.Overlay>

        <TransitionSeries.Sequence name="Dirty-Tile Codec" durationInFrames={125}>
          <DirtyTileCodec
            name="Dirty-Tile Speed Scene"
            headline="ONLY PIXELS THAT MOVE"
            style={{ backgroundColor: "#09090C" }}
          />
        </TransitionSeries.Sequence>

        <TransitionSeries.Transition
          presentation={slide({ direction: "from-right" })}
          timing={springTiming({
            config: { damping: 200 },
            durationInFrames: 15,
          })}
        />

        <TransitionSeries.Sequence
          name="Portable & Android"
          durationInFrames={125}
        >
          <PortableAndAndroid
            name="Portable Android Scene"
            headline="USB portable."
            style={{ backgroundColor: "#09090C" }}
          />
        </TransitionSeries.Sequence>

        <TransitionSeries.Overlay durationInFrames={18}>
          <CrimsonLightLeak name="Crimson Cut Leak 2" />
        </TransitionSeries.Overlay>

        <TransitionSeries.Sequence
          name="Zero-Install Viewer"
          durationInFrames={115}
        >
          <ZeroInstallViewer
            name="Zero-Install Browser Scene"
            headline="Open a tab. Take control."
            style={{ backgroundColor: "#09090C" }}
          />
        </TransitionSeries.Sequence>

        <TransitionSeries.Transition
          presentation={wipe({ direction: "from-left" })}
          timing={linearTiming({ durationInFrames: 15 })}
        />

        <TransitionSeries.Sequence
          name="Architecture & Proof"
          durationInFrames={120}
        >
          <ArchitectureVerified
            name="Architecture Verification Scene"
            style={{ backgroundColor: "#09090C" }}
          />
        </TransitionSeries.Sequence>

        <TransitionSeries.Transition
          presentation={fade()}
          timing={linearTiming({ durationInFrames: 15 })}
        />

        <TransitionSeries.Sequence name="Closing CTA" durationInFrames={120}>
          <ClosingCTA
            name="Closing Release Scene"
            repoUrl="github.com/Dafenxz0/blooddesk"
            style={{ backgroundColor: "#09090C" }}
          />
        </TransitionSeries.Sequence>
      </TransitionSeries>

      <Track name="SFX">
        <Audio
          name="Intro Shutter"
          src={staticFile("sfx/shutter-modern.wav")}
          from={10}
          durationInFrames={20}
          volume={0.34}
        />
        <Audio
          name="Wipe Whoosh 1"
          src={staticFile("sfx/whoosh.wav")}
          from={95}
          durationInFrames={18}
          volume={0.28}
        />
        <Audio
          name="Footprint Lock"
          src={staticFile("sfx/switch.wav")}
          from={132}
          durationInFrames={22}
          volume={0.3}
        />
        <Audio
          name="Crimson Cut 1"
          src={staticFile("sfx/whip.wav")}
          from={215}
          durationInFrames={24}
          volume={0.26}
        />
        <Audio
          name="Tile Reticle Lock"
          src={staticFile("sfx/switch.wav")}
          from={248}
          durationInFrames={22}
          volume={0.28}
        />
        <Audio
          name="Slide Whoosh 2"
          src={staticFile("sfx/whoosh.wav")}
          from={330}
          durationInFrames={18}
          volume={0.28}
        />
        <Audio
          name="Crimson Cut 2"
          src={staticFile("sfx/whip.wav")}
          from={450}
          durationInFrames={24}
          volume={0.26}
        />
        <Audio
          name="Blueprint Wipe"
          src={staticFile("sfx/whoosh.wav")}
          from={555}
          durationInFrames={18}
          volume={0.28}
        />
        <Audio
          name="Finale Shutter"
          src={staticFile("sfx/shutter-modern.wav")}
          from={670}
          durationInFrames={20}
          volume={0.35}
        />
      </Track>
    </>
  );
};
