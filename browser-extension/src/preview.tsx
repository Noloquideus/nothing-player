import React from "react";
import { createRoot } from "react-dom/client";
import { App } from "./App";
import type { Client, Command, Snapshot, Track } from "./protocol";
const tracks: Track[] = [
  ["Neon Observatory", "Aster Array", "Signal Archive", 246000],
  ["Static Bloom", "Aster Array", "Signal Archive", 198000],
  ["Midnight Protocol", "Null Meridian", "Night Transit", 217000],
  ["Parallel Lines", "Echo District", "Glass Horizon", 230000],
  ["Redshift", "Aster Array", "Signal Archive", 181000],
  ["Silent City", "Null Meridian", "Night Transit", 210000],
  ["Orbit 09", "Echo District", "Glass Horizon", 265000],
].map(([title, artist, album, duration], i) => ({
  id: `demo-${i}`,
  title: String(title),
  artist: String(artist),
  album: String(album),
  durationMs: Number(duration),
  radio: false,
  available: true,
}));
function artwork() {
  const canvas = document.createElement("canvas");
  canvas.width = 192;
  canvas.height = 192;
  const c = canvas.getContext("2d")!;
  c.fillStyle = "#09090b";
  c.fillRect(0, 0, 192, 192);
  for (let y = 3; y < 192; y += 4) {
    for (let x = 3; x < 192; x += 4) {
      const dx = x - 96,
        dy = y - 96,
        r = Math.hypot(dx, dy),
        a = Math.atan2(dy, dx);
      const shell = Math.exp(-((r - 59 - 9 * Math.sin(a * 3)) ** 2) / 340);
      const band = Math.max(0, Math.sin(r / 8 + a * 4));
      const intensity = shell * (0.35 + 0.65 * band);
      c.fillStyle =
        x + y > 184
          ? `rgba(255,32,49,${intensity})`
          : `rgba(245,245,245,${intensity})`;
      c.beginPath();
      c.arc(x, y, 1.1 + intensity * 0.65, 0, Math.PI * 2);
      c.fill();
    }
  }
  return canvas.toDataURL("image/jpeg", 0.92);
}
const snapshot: Snapshot = {
  track: tracks[0],
  playing: true,
  positionMs: 93000,
  volume: 0.68,
  shuffle: false,
  repeat: "All",
  accent: "#ff2636",
  motion: true,
  libraryCount: tracks.length,
  queueCount: tracks.length,
  output: "WASAPI shared · 48 kHz float",
  cover: artwork(),
  lyric: "Signal reaches the horizon",
  nextLyric: "Light traces the path ahead",
  levels: Array.from(
    { length: 24 },
    (_, i) => 0.2 + 0.65 * Math.abs(Math.sin(i * 0.62)),
  ),
  queue: [...tracks],
  presets: ["Pure Audio", "Night Drive", "Studio Reference", "Headphones"],
  preset: "Studio Reference",
};
const params = new URLSearchParams(location.search);
const initial = (params.get("tab") || "player") as
  | "player"
  | "library"
  | "queue"
  | "sound";
const offline = params.has("offline");
const client: Client = {
  async request<T>(command: Command) {
    if (offline) throw new Error("Nothing Player is not connected.");
    switch (command.action) {
      case "search":
        return {
          tracks: tracks.filter((t) =>
            `${t.title} ${t.artist} ${t.album}`
              .toLowerCase()
              .includes(command.query.toLowerCase()),
          ),
        } as T;
      case "toggle":
        snapshot.playing = !snapshot.playing;
        break;
      case "seek":
        snapshot.positionMs = command.positionMs;
        break;
      case "volume":
        snapshot.volume = command.value;
        break;
      case "play":
      case "queue_play":
        snapshot.track = tracks.find((t) => t.id === command.id) || tracks[0];
        snapshot.positionMs = 0;
        break;
      case "preset":
        snapshot.preset = command.name;
        break;
      case "shuffle":
        snapshot.shuffle = !snapshot.shuffle;
        break;
      case "repeat":
        snapshot.repeat =
          snapshot.repeat === "Off"
            ? "All"
            : snapshot.repeat === "All"
              ? "Track"
              : "Off";
        break;
      case "next":
        snapshot.track =
          tracks[
            (tracks.findIndex((t) => t.id === snapshot.track?.id) + 1) %
              tracks.length
          ];
        snapshot.positionMs = 0;
        break;
      case "previous":
        snapshot.track =
          tracks[
            (tracks.findIndex((t) => t.id === snapshot.track?.id) +
              tracks.length -
              1) %
              tracks.length
          ];
        snapshot.positionMs = 0;
        break;
    }
    return { ...snapshot } as T;
  },
  close() {},
};
createRoot(document.getElementById("root")!).render(
  <App client={client} initialView={initial} />,
);
