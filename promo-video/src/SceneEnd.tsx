import {
  Img,
  Interactive,
  interpolate,
  staticFile,
  useCurrentFrame,
} from "remotion";
import { Panel, Rise } from "./Panel";
import { C, ease, SERIF } from "./theme";

export const SceneEnd = () => {
  const frame = useCurrentFrame();
  return (
    <Panel color={C.greenDark}>
      <div
        style={{
          position: "absolute",
          left: 80,
          right: 60,
          top: 430,
          color: "white",
        }}
      >
        <Interactive.Div
          name="Ikon"
          style={{
            width: 192,
            height: 192,
            transformOrigin: "left bottom",
            opacity: interpolate(frame, [8, 16], [0, 1], ease),
            scale: interpolate(frame, [8, 30], [0.7, 1], ease),
          }}
        >
          <Img
            src={staticFile("icon.png")}
            style={{ width: 192, height: 192 }}
          />
        </Interactive.Div>
        <Rise
          name="Nama aplikasi"
          at={14}
          style={{
            marginTop: 44,
            fontSize: 142,
            fontWeight: 700,
            letterSpacing: -6,
          }}
        >
          Dompet DEN
        </Rise>
        <Rise
          name="Slogan"
          at={20}
          style={{
            marginTop: 16,
            fontFamily: SERIF,
            fontSize: 88,
            lineHeight: 1.2,
            letterSpacing: -2,
          }}
        >
          Satu angka
          <br />
          untuk hari ini.
        </Rise>
        <Rise name="Ajakan" at={30} style={{ marginTop: 120 }}>
          <div
            style={{
              display: "inline-block",
              padding: "34px 52px",
              borderRadius: 32,
              backgroundColor: "white",
              color: C.greenDark,
              fontSize: 56,
              fontWeight: 700,
            }}
          >
            Unduh APK di GitHub
          </div>
          <div
            style={{
              marginTop: 40,
              fontSize: 46,
              lineHeight: 1.5,
              color: "#DEEAE4",
            }}
          >
            Danzel5005/Money-Management
            <br />
            Android 7.0 ke atas
          </div>
        </Rise>
      </div>
    </Panel>
  );
};
