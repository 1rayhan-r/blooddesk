import { Composition, Folder } from "remotion";
import { BloodDeskPromo } from "./BloodDeskPromo";
import { ArchitectureVerified } from "./scenes/ArchitectureVerified";
import { ClosingCTA } from "./scenes/ClosingCTA";
import { DirtyTileCodec } from "./scenes/DirtyTileCodec";
import { FootprintDuel } from "./scenes/FootprintDuel";
import { OpeningHook } from "./scenes/OpeningHook";
import { PortableAndAndroid } from "./scenes/PortableAndAndroid";
import { ZeroInstallViewer } from "./scenes/ZeroInstallViewer";

export const RemotionRoot: React.FC = () => {
  return (
    <>
      <Composition
        id="BloodDeskPromo"
        component={BloodDeskPromo}
        width={1920}
        height={1080}
        fps={30}
        durationInFrames={780}
      />

      <Folder name="Scenes">
        <Composition
          id="OpeningHook"
          component={OpeningHook}
          width={1920}
          height={1080}
          fps={30}
          durationInFrames={110}
          defaultProps={{
            subtitle: "Remote desktop forged in Blood. Arterial speed, zero bloat.",
            style: { backgroundColor: "#09090C" },
          }}
        />
        <Composition
          id="FootprintDuel"
          component={FootprintDuel}
          width={1920}
          height={1080}
          fps={30}
          durationInFrames={125}
          defaultProps={{
            headline: "1.2 MB portable.",
            style: { backgroundColor: "#09090C" },
          }}
        />
        <Composition
          id="DirtyTileCodec"
          component={DirtyTileCodec}
          width={1920}
          height={1080}
          fps={30}
          durationInFrames={125}
          defaultProps={{
            headline: "ONLY PIXELS THAT MOVE",
            style: { backgroundColor: "#09090C" },
          }}
        />
        <Composition
          id="PortableAndAndroid"
          component={PortableAndAndroid}
          width={1920}
          height={1080}
          fps={30}
          durationInFrames={125}
          defaultProps={{
            headline: "USB portable.",
            style: { backgroundColor: "#09090C" },
          }}
        />
        <Composition
          id="ZeroInstallViewer"
          component={ZeroInstallViewer}
          width={1920}
          height={1080}
          fps={30}
          durationInFrames={115}
          defaultProps={{
            headline: "Open a tab. Take control.",
            style: { backgroundColor: "#09090C" },
          }}
        />
        <Composition
          id="ArchitectureVerified"
          component={ArchitectureVerified}
          width={1920}
          height={1080}
          fps={30}
          durationInFrames={120}
          defaultProps={{
            style: { backgroundColor: "#09090C" },
          }}
        />
        <Composition
          id="ClosingCTA"
          component={ClosingCTA}
          width={1920}
          height={1080}
          fps={30}
          durationInFrames={120}
          defaultProps={{
            repoUrl: "github.com/Dafenxz0/blooddesk",
            style: { backgroundColor: "#09090C" },
          }}
        />
      </Folder>
    </>
  );
};
