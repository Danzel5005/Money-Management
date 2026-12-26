import React from "react";
import {
  AbsoluteFill,
  Interactive,
  interpolate,
  useCurrentFrame,
} from "remotion";
import { ease, INTER } from "./theme";

/** Latar satu adegan. Naik menutupi adegan sebelumnya, kecuali adegan pertama. */
export const Panel: React.FC<{
  readonly color: string;
  readonly first?: boolean;
  readonly children: React.ReactNode;
}> = ({ color, first, children }) => {
  const frame = useCurrentFrame();
  return (
    <AbsoluteFill
      style={{
        backgroundColor: color,
        fontFamily: INTER,
        fontVariantNumeric: "tabular-nums",
        overflow: "hidden",
        translate: first
          ? undefined
          : interpolate(frame, [0, 18], ["0px 1920px", "0px 0px"], ease),
        borderRadius: first ? 0 : interpolate(frame, [6, 18], [90, 0], ease),
      }}
    >
      {children}
    </AbsoluteFill>
  );
};

/** Teks yang naik sedikit sambil muncul. */
export const Rise: React.FC<{
  readonly at: number;
  readonly name: string;
  readonly style?: React.CSSProperties;
  readonly children: React.ReactNode;
}> = ({ at, name, style, children }) => {
  const frame = useCurrentFrame();
  return (
    <Interactive.Div
      name={name}
      style={{
        ...style,
        opacity: interpolate(frame, [at, at + 12], [0, 1], ease),
        translate: interpolate(
          frame,
          [at, at + 20],
          ["0px 50px", "0px 0px"],
          ease,
        ),
      }}
    >
      {children}
    </Interactive.Div>
  );
};
