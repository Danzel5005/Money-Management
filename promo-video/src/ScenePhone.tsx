import {
  Img,
  Interactive,
  interpolate,
  staticFile,
  useCurrentFrame,
} from "remotion";
import { Panel, Rise } from "./Panel";
import { C, ease, SERIF } from "./theme";

export const ScenePhone = () => {
  const frame = useCurrentFrame();
  return (
    <Panel color={C.body}>
      <Rise
        name="Judul privasi"
        at={6}
        style={{
          position: "absolute",
          left: 80,
          right: 60,
          top: 250,
          fontFamily: SERIF,
          fontSize: 112,
          lineHeight: 1.12,
          letterSpacing: -3,
          color: C.ink,
        }}
      >
        Tanpa akun.
        <br />
        <span style={{ color: C.green }}>Datamu tetap di HP.</span>
      </Rise>
      <Interactive.Div
        name="HP"
        style={{
          position: "absolute",
          left: 170,
          top: 640,
          width: 740,
          boxSizing: "border-box",
          padding: 20,
          borderRadius: 70,
          backgroundColor: "#0B0E0C",
          boxShadow: "0 0 0 5px #8E9992, 0 50px 90px rgba(23,36,28,0.28)",
          translate: interpolate(
            frame,
            [4, 34],
            ["0px 500px", "0px 0px"],
            ease,
          ),
        }}
      >
        <Img
          src={staticFile("beranda.png")}
          style={{ width: "100%", display: "block", borderRadius: 50 }}
        />
      </Interactive.Div>
    </Panel>
  );
};
