export type Track = {
  id: string;
  title: string;
  artist: string;
  album: string;
  durationMs: number;
  radio: boolean;
  available: boolean;
};
export type Snapshot = {
  track: Track | null;
  playing: boolean;
  positionMs: number;
  volume: number;
  shuffle: boolean;
  repeat: string;
  accent: string;
  motion: boolean;
  libraryCount: number;
  queueCount: number;
  output: string;
  cover: string | null;
  lyric: string;
  nextLyric: string;
  levels: number[];
  queue: Track[];
  presets: string[];
  preset: string;
};
export type Command =
  | {
      action:
        | "snapshot"
        | "toggle"
        | "next"
        | "previous"
        | "shuffle"
        | "repeat";
    }
  | { action: "search"; query: string }
  | { action: "seek"; positionMs: number }
  | { action: "volume"; value: number }
  | { action: "play" | "enqueue" | "queue_play"; id: string }
  | { action: "preset"; name: string }
  | {
      action: "show";
      page: "Library" | "Now playing" | "Queue" | "Studio" | "Recognize";
    };
export interface Client {
  request<T>(command: Command): Promise<T>;
  close(): void;
}
export const HOST = "dev.noloquideus.nothingplayer";
export const CHROME_ID = "khahelejgnlfaphaohghjiobpfjgkamk";
export const FIREFOX_ID = "nothing-player@noloquideus.dev";
export const MAX_WIRE_SIZE = 16384;
export function envelope(command: Command) {
  return { version: 1, ...command };
}
export function unwrap<T>(value: unknown): T {
  if (typeof value !== "object" || value === null || !("ok" in value))
    throw new Error("Invalid response from Nothing Player");
  const response = value as { ok: unknown; data?: T; message?: unknown };
  if (response.ok !== true)
    throw new Error(
      typeof response.message === "string"
        ? response.message
        : "Nothing Player is unavailable",
    );
  if (response.data === undefined) throw new Error("Missing response data");
  return response.data;
}
export const formatTime = (ms: number) => {
  const seconds = Math.max(0, Math.floor(ms / 1000));
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, "0")}`;
};
export const safeCover = (url: string | null | undefined) =>
  typeof url === "string" &&
  /^data:image\/jpeg;base64,[A-Za-z0-9+/=]+$/.test(url)
    ? url
    : null;
export const safeAccent = (value: string | undefined) =>
  typeof value === "string" && /^#[0-9a-f]{6}$/i.test(value)
    ? value
    : "#ff2636";
