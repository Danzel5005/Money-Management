import { Audio } from "@remotion/media";
import { Sequence, staticFile } from "remotion";
import { SceneAllowance } from "./SceneAllowance";
import { SceneCalendar } from "./SceneCalendar";
import { SceneEnd } from "./SceneEnd";
import { ScenePhone } from "./ScenePhone";
import { SceneQuestion } from "./SceneQuestion";

// Tiap adegan tetap tampil 20 frame saat ditutup adegan berikutnya.
// Kalau waktunya diubah, samakan juga frame efek di make-audio.py.
export const Promo = () => (
  <>
    <Sequence name="1 Pertanyaan" durationInFrames={125}>
      <SceneQuestion />
    </Sequence>
    <Sequence name="2 Jatah" from={105} durationInFrames={200}>
      <SceneAllowance />
    </Sequence>
    <Sequence name="3 Kalender" from={285} durationInFrames={155}>
      <SceneCalendar />
    </Sequence>
    <Sequence name="4 HP" from={420} durationInFrames={95}>
      <ScenePhone />
    </Sequence>
    <Sequence name="5 Penutup" from={495} durationInFrames={105}>
      <SceneEnd />
    </Sequence>
    <Audio name="Soundtrack" src={staticFile("soundtrack.wav")} />
  </>
);
