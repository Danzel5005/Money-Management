import { Interactive, interpolate, useCurrentFrame } from "remotion";
import { Panel, Rise } from "./Panel";
import { C, ease, SERIF } from "./theme";

export const SceneQuestion = () => {
  const frame = useCurrentFrame();
  return (
    <Panel color={C.body} first>
      <Interactive.Div
        name="Saldo"
        style={{
          position: "absolute",
          left: 80,
          top: 420,
          transformOrigin: "left top",
          color: C.ink,
          scale: interpolate(frame, [30, 50], [1, 0.62], ease),
          translate: interpolate(
            frame,
            [30, 50],
            ["0px 230px", "0px 0px"],
            ease,
          ),
        }}
      >
        <div style={{ fontSize: 54, color: C.muted, marginBottom: 14 }}>
          Saldo kamu
        </div>
        <div style={{ fontSize: 142, fontWeight: 700, letterSpacing: -5 }}>
          Rp3.896.000
        </div>
      </Interactive.Div>
      <Rise
        name="Pertanyaan"
        at={38}
        style={{
          position: "absolute",
          left: 80,
          right: 60,
          top: 730,
          fontFamily: SERIF,
          fontSize: 152,
          lineHeight: 1.12,
          letterSpacing: -4,
          color: C.ink,
        }}
      >
        Hari ini sisa
        <br />
        jatah jajan
        <br />
        <span style={{ color: C.green }}>berapa?</span>
      </Rise>
    </Panel>
  );
};
