import { Interactive, interpolate, useCurrentFrame } from "remotion";
import { Panel, Rise } from "./Panel";
import { C, ease, rupiah } from "./theme";

const LIMIT = 75000;

const Purchase: React.FC<{
  readonly at: number;
  readonly label: string;
  readonly amount: number;
}> = ({ at, label, amount }) => (
  <Rise
    name={label}
    at={at}
    style={{
      display: "flex",
      justifyContent: "space-between",
      padding: "38px 0",
      borderBottom: `2px solid ${C.darkTrack}`,
      fontSize: 54,
      color: C.darkInk,
    }}
  >
    <span>{label}</span>
    <span style={{ fontWeight: 600 }}>−{rupiah(amount)}</span>
  </Rise>
);

export const SceneAllowance = () => {
  const frame = useCurrentFrame();
  const left =
    LIMIT -
    interpolate(frame, [52, 68], [0, 15000], ease) -
    interpolate(frame, [84, 100], [0, 8000], ease);
  return (
    <Panel color={C.dark}>
      <div style={{ position: "absolute", left: 80, right: 80, top: 370 }}>
        <Rise
          name="Label jatah"
          at={10}
          style={{ fontSize: 58, color: C.darkMuted }}
        >
          Sisa jatah hari ini
        </Rise>
        <Interactive.Div
          name="Angka jatah"
          style={{
            fontSize: 208,
            fontWeight: 700,
            letterSpacing: -9,
            lineHeight: 1.25,
            color: C.mint,
            marginLeft: -8,
            opacity: interpolate(frame, [14, 26], [0, 1], ease),
          }}
        >
          {rupiah(Math.round(left / 100) * 100)}
        </Interactive.Div>
        <div
          style={{
            height: 46,
            borderRadius: 23,
            backgroundColor: C.darkTrack,
            overflow: "hidden",
            marginTop: 20,
          }}
        >
          <div
            style={{
              height: "100%",
              borderRadius: 23,
              backgroundColor: C.mint,
              width: `${interpolate(frame, [18, 40], [0, 1], ease) * (left / LIMIT) * 100}%`,
            }}
          />
        </div>
        <div style={{ marginTop: 44 }}>
          <Purchase at={48} label="Makan siang" amount={15000} />
          <Purchase at={80} label="Es kopi" amount={8000} />
        </div>
        <Rise
          name="Sisa hari"
          at={121}
          style={{
            marginTop: 70,
            fontSize: 84,
            fontWeight: 700,
            letterSpacing: -3,
            lineHeight: 1.2,
            color: C.darkInk,
          }}
        >
          Saldomu cukup untuk
          <br />
          <span style={{ color: C.mint }}>50 hari lagi.</span>
        </Rise>
      </div>
    </Panel>
  );
};
