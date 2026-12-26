import { interpolate, useCurrentFrame } from "remotion";
import { Panel, Rise } from "./Panel";
import { C, clamp, ease, SERIF } from "./theme";

const OVER = [3, 7, 11, 13, 20];
const NEAR = [6, 16, 21];
const TODAY = 26;
const STATUS = {
  safe: { bg: "#E8F2EB", ink: C.green, mark: "" },
  near: { bg: "#FFF1CF", ink: "#845E17", mark: "!" },
  over: { bg: "#FFDDD8", ink: "#A44B43", mark: "↗" },
};
const statusOf = (day: number) =>
  OVER.includes(day)
    ? STATUS.over
    : NEAR.includes(day)
      ? STATUS.near
      : STATUS.safe;

const Day: React.FC<{ readonly day: number }> = ({ day }) => {
  const frame = useCurrentFrame();
  const future = day > TODAY;
  const at = 18 + (day - 1) * 2;
  const s = statusOf(day);
  const on = future ? 0 : interpolate(frame, [at, at + 6], [0, 1], clamp);
  return (
    <div
      style={{
        gridColumn: day === 1 ? 3 : undefined, // 1 Desember 2026 hari Selasa
        height: 112,
        borderRadius: 24,
        position: "relative",
        border: future ? "3px solid #6A987C" : "3px solid #E9ECE7",
        color: C.muted,
        fontSize: 40,
      }}
    >
      <div
        style={{
          position: "absolute",
          inset: 0,
          paddingTop: 14,
          textAlign: "center",
        }}
      >
        {day}
      </div>
      <div
        style={{
          position: "absolute",
          inset: -3,
          paddingTop: 17,
          borderRadius: 24,
          textAlign: "center",
          backgroundColor: s.bg,
          color: s.ink,
          fontWeight: 600,
          opacity: on,
          scale: interpolate(frame, [at, at + 12], [0.8, 1], ease),
          boxShadow: day === TODAY ? `inset 0 0 0 6px ${C.green}` : undefined,
        }}
      >
        {day}
        <div style={{ fontSize: 30, lineHeight: 1, fontWeight: 800 }}>
          {s.mark}
        </div>
      </div>
    </div>
  );
};

const Legend: React.FC<{
  readonly mark: string;
  readonly bg: string;
  readonly ink: string;
  readonly label: string;
}> = ({ mark, bg, ink, label }) => (
  <div style={{ display: "flex", alignItems: "center", gap: 14 }}>
    <div
      style={{
        width: 48,
        height: 48,
        borderRadius: 14,
        backgroundColor: bg,
        color: ink,
        fontWeight: 800,
        fontSize: 30,
        lineHeight: "48px",
        textAlign: "center",
      }}
    >
      {mark}
    </div>
    {label}
  </div>
);

export const SceneCalendar = () => (
  <Panel color={C.greenDark}>
    <Rise
      name="Judul kalender"
      at={8}
      style={{
        position: "absolute",
        left: 80,
        right: 60,
        top: 250,
        fontFamily: SERIF,
        fontSize: 112,
        lineHeight: 1.12,
        letterSpacing: -3,
        color: "white",
      }}
    >
      Kelihatan, hari
      <br />
      mana yang boros.
    </Rise>
    <div
      style={{
        position: "absolute",
        left: 60,
        right: 60,
        top: 570,
        padding: "44px 36px 48px",
        borderRadius: 56,
        backgroundColor: "white",
        color: C.ink,
      }}
    >
      <div
        style={{
          fontSize: 50,
          fontWeight: 700,
          textAlign: "center",
          marginBottom: 30,
        }}
      >
        Desember 2026
      </div>
      <div
        style={{
          display: "grid",
          gridTemplateColumns: "repeat(7, 1fr)",
          gap: 12,
        }}
      >
        {["Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab"].map((d) => (
          <div
            key={d}
            style={{
              textAlign: "center",
              fontSize: 34,
              color: C.muted,
              paddingBottom: 8,
            }}
          >
            {d}
          </div>
        ))}
        {new Array(31).fill(0).map((_, i) => (
          <Day key={i} day={i + 1} />
        ))}
      </div>
      <Rise
        name="Keterangan"
        at={74}
        style={{
          display: "flex",
          justifyContent: "space-between",
          marginTop: 40,
          fontSize: 36,
        }}
      >
        <Legend {...STATUS.safe} mark="✓" label="Aman" />
        <Legend {...STATUS.near} label="Hampir habis" />
        <Legend {...STATUS.over} label="Keluar jatah" />
      </Rise>
    </div>
  </Panel>
);
