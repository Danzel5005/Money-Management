import { loadFont } from "@remotion/fonts";
import { Easing, staticFile } from "remotion";

loadFont({ family: "Inter", url: staticFile("inter.ttf"), weight: "100 900" });
loadFont({
  family: "Source Serif",
  url: staticFile("serif.woff2"),
  weight: "200 900",
});

export const INTER = "Inter, sans-serif";
export const SERIF = "'Source Serif', serif";

// Nilai dari ui/theme aplikasi Android
export const C = {
  ink: "#202B25",
  muted: "#59645D",
  green: "#277451",
  greenDark: "#1D5E41",
  body: "#F1F4F1",
  dark: "#151B18",
  mint: "#62C190",
  darkInk: "#E7ECE8",
  darkMuted: "#A3AEA6",
  darkTrack: "#303A35",
};

export const clamp = {
  extrapolateLeft: "clamp",
  extrapolateRight: "clamp",
} as const;
export const OUT = Easing.bezier(0.16, 1, 0.3, 1);
export const ease = { ...clamp, easing: OUT };

export const rupiah = (n: number) =>
  "Rp" +
  Math.round(n)
    .toString()
    .replace(/\B(?=(\d{3})+$)/g, ".");
