import React, { useEffect, useRef, useState } from "react";
import type { Client, Command, Snapshot, Track } from "./protocol";
import { formatTime, safeAccent, safeCover } from "./protocol";
import "./style.css";

type View = "player" | "library" | "queue" | "sound";
const tabs: { id: View; label: string; icon: string }[] = [
  { id: "player", label: "Player", icon: "play" },
  { id: "library", label: "Library", icon: "library" },
  { id: "queue", label: "Queue", icon: "queue" },
  { id: "sound", label: "Sound", icon: "sound" },
];
function Icon({ name, size = 19 }: { name: string; size?: number }) {
  const paths: Record<string, React.ReactNode> = {
    play: <path d="m9 5 12 7-12 7z" fill="currentColor" stroke="none" />,
    pause: (
      <>
        <path
          d="M8 5h3v14H8zM15 5h3v14h-3z"
          fill="currentColor"
          stroke="none"
        />
      </>
    ),
    previous: (
      <>
        <path d="M5 5v14M19 5 8 12l11 7z" />
      </>
    ),
    next: <path d="M19 5v14M5 5l11 7-11 7z" />,
    shuffle: (
      <>
        <path d="M3 7h3c4 0 7 10 11 10h4M17 13l4 4-4 4M3 17h3c2 0 3-2 5-5m3-4c1-1 2-1 3-1h4m-4-4 4 4-4 4" />
      </>
    ),
    repeat: (
      <path d="M4 10V7l3-3m-3 3h12a4 4 0 0 1 4 4M20 14v3l-3 3m3-3H8a4 4 0 0 1-4-4" />
    ),
    library: <path d="M4 4h3v16H4zm6 0h3v16h-3zm6 1 3-1 4 15-3 1z" />,
    queue: <path d="M4 5h16M4 10h16M4 15h8l6 4v-8l-6 4" />,
    sound: <path d="M4 4v16M12 4v16M20 4v16M1 8h6M9 15h6M17 10h6" />,
    volume: (
      <path d="M4 9h4l5-4v14l-5-4H4zM16 9a4 4 0 0 1 0 6m2-9a8 8 0 0 1 0 12" />
    ),
    search: (
      <>
        <circle cx="10" cy="10" r="6" />
        <path d="m15 15 5 5" />
      </>
    ),
    external: <path d="M14 4h6v6m0-6-9 9m9 1v6H4V4h6" />,
    scan: (
      <>
        <circle cx="12" cy="12" r="8" />
        <path d="M12 3v3m0 12v3M3 12h3m12 0h3M8 12h2l2-4 2 8 2-4" />
      </>
    ),
    plus: <path d="M12 5v14M5 12h14" />,
  };
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
      fill="none"
      aria-hidden="true"
    >
      {paths[name]}
    </svg>
  );
}
function IconButton({
  icon,
  label,
  onClick,
  active = false,
  disabled = false,
  large = false,
}: {
  icon: string;
  label: string;
  onClick: () => void;
  active?: boolean;
  disabled?: boolean;
  large?: boolean;
}) {
  return (
    <button
      className={`icon-button ${active ? "active" : ""} ${large ? "large" : ""}`}
      title={label}
      aria-label={label}
      onClick={onClick}
      disabled={disabled}
    >
      <Icon name={icon} size={large ? 25 : 20} />
    </button>
  );
}
function TrackArt({
  cover,
  playing = false,
  levels = [],
}: {
  cover?: string | null;
  playing?: boolean;
  levels?: number[];
}) {
  const art = safeCover(cover);
  return (
    <div className={`artwork ${playing ? "playing" : ""}`}>
      {art ? (
        <img src={art} alt="Album artwork" />
      ) : (
        <div className="fallback-art">
          <div className="dots-orbit" />
          <div className="dots-core">N.</div>
        </div>
      )}
      <div className="art-overlay" />
      <div className="art-mark">NOTHING / AUDIO</div>
      <div className="art-meter" aria-hidden="true">
        {Array.from({ length: 24 }, (_, i) => (
          <i
            key={i}
            style={{ height: `${Math.round(10 + 80 * (levels[i] ?? 0.11))}%` }}
          />
        ))}
      </div>
    </div>
  );
}
function TrackRow({
  track,
  current,
  onPlay,
  onQueue,
}: {
  track: Track;
  current?: boolean;
  onPlay: () => void;
  onQueue?: () => void;
}) {
  return (
    <div className={`track-row ${current ? "current" : ""}`}>
      <button
        className="track-main"
        onClick={onPlay}
        disabled={!track.available}
      >
        <span className="track-dot">
          <Icon name={current ? "pause" : "play"} size={15} />
        </span>
        <span className="track-text">
          <strong>{track.title}</strong>
          <small>{track.artist || "Unknown artist"}</small>
        </span>
        <span className="mono duration">
          {track.radio ? "LIVE" : formatTime(track.durationMs)}
        </span>
      </button>
      {onQueue && (
        <IconButton
          icon="plus"
          label={`Add ${track.title} to queue`}
          onClick={onQueue}
          disabled={!track.available}
        />
      )}
    </div>
  );
}
export function App({
  client,
  initialView = "player",
}: {
  client: Client;
  initialView?: View;
}) {
  const [view, setView] = useState<View>(initialView),
    [snapshot, setSnapshot] = useState<Snapshot | null>(null),
    [connected, setConnected] = useState(false),
    [error, setError] = useState(""),
    [query, setQuery] = useState(""),
    [results, setResults] = useState<Track[]>([]),
    [searching, setSearching] = useState(false),
    [notice, setNotice] = useState("");
  const busy = useRef(false),
    mounted = useRef(true),
    searchId = useRef(0);
  const [seeking, setSeeking] = useState<number | null>(null),
    [volumeDraft, setVolumeDraft] = useState<number | null>(null);
  const fetchSnapshot = async () => {
    if (busy.current) return;
    busy.current = true;
    try {
      const next = await client.request<Snapshot>({ action: "snapshot" });
      if (mounted.current) {
        setSnapshot(next);
        setConnected(true);
        setError("");
      }
    } catch (e) {
      if (mounted.current) {
        setConnected(false);
        setError(e instanceof Error ? e.message : "Connection unavailable");
      }
    } finally {
      busy.current = false;
    }
  };
  useEffect(() => {
    mounted.current = true;
    void fetchSnapshot();
    const timer = setInterval(() => void fetchSnapshot(), 1300);
    return () => {
      mounted.current = false;
      clearInterval(timer);
      client.close();
    };
  }, [client]);
  useEffect(() => {
    if (view !== "library" || !connected) return;
    const id = ++searchId.current;
    setSearching(true);
    const timer = setTimeout(async () => {
      try {
        const value = await client.request<{ tracks: Track[] }>({
          action: "search",
          query,
        });
        if (id === searchId.current && mounted.current)
          setResults(value.tracks);
      } catch (e) {
        if (id === searchId.current && mounted.current)
          setNotice("Search failed. Reconnect and try again.");
      } finally {
        if (id === searchId.current && mounted.current) setSearching(false);
      }
    }, 180);
    return () => {
      ++searchId.current;
      clearTimeout(timer);
    };
  }, [query, view, connected, client]);
  async function act(command: Command, success?: string) {
    if (busy.current && command.action === "snapshot") return;
    try {
      const next = await client.request<Snapshot>(command);
      if (mounted.current) {
        setSnapshot(next);
        setConnected(true);
        setNotice(success ?? "");
        setError("");
      }
    } catch (e) {
      if (mounted.current)
        setNotice(e instanceof Error ? e.message : "Command failed");
    } finally {
      setSeeking(null);
      setVolumeDraft(null);
    }
  }
  const s = snapshot,
    t = s?.track,
    canSeek = Boolean(connected && t && !t.radio && t.durationMs > 0),
    selectedPosition = seeking ?? s?.positionMs ?? 0;
  return (
    <main
      className={`app ${s?.motion === false ? "reduce-motion" : ""}`}
      style={{ "--accent": safeAccent(s?.accent) } as React.CSSProperties}
    >
      <header className="topbar">
        <div className="brand">
          <span className="brand-icon">
            <i />
            <i />
            <i />
            <i />
            <i />
            <i />
            <i />
            <i />
            <i />
          </span>
          <div>
            <h1>NOTHING PLAYER</h1>
            <p>BROWSER COMPANION / 01</p>
          </div>
        </div>
        <div className={`connection ${connected ? "online" : ""}`}>
          <span />
          {connected ? "LINKED" : "OFFLINE"}
        </div>
      </header>
      {!connected ? (
        <section className="offline">
          <div className="connect-mark">
            <Icon name="external" size={44} />
          </div>
          <p className="eyebrow">DESKTOP CONNECTION</p>
          <h2>
            Your music lives
            <br />
            on your desktop.
          </h2>
          <p>{error || "Connecting to Nothing Player…"}</p>
          <ol>
            <li>Open Nothing Player for Windows.</li>
            <li>Settings → Enable browser connection.</li>
            <li>Return here and reconnect.</li>
          </ol>
          <button className="primary" onClick={() => void fetchSnapshot()}>
            RECONNECT <span>↗</span>
          </button>
          <a
            href="https://github.com/Noloquideus/nothing-player/releases"
            target="_blank"
            rel="noreferrer"
          >
            Get Windows player ↗
          </a>
        </section>
      ) : (
        <>
          <nav className="tabs" aria-label="Player sections">
            {tabs.map((tab) => (
              <button
                key={tab.id}
                className={view === tab.id ? "selected" : ""}
                aria-current={view === tab.id ? "page" : undefined}
                onClick={() => {
                  setView(tab.id);
                  setNotice("");
                }}
              >
                <Icon name={tab.icon} size={17} />
                {tab.label}
              </button>
            ))}
          </nav>
          <section className="body" aria-label={view}>
            {view === "player" && (
              <>
                <div className="player-top">
                  <TrackArt
                    cover={s?.cover}
                    playing={s?.playing}
                    levels={s?.levels}
                  />
                  <div className="track-head">
                    <p className="eyebrow">
                      {s?.playing ? "NOW PLAYING" : t ? "PAUSED" : "READY"}
                    </p>
                    <h2>{t?.title || "Choose your music"}</h2>
                    <p className="artist">
                      {t?.artist || "Your library, one click away."}
                    </p>
                    <p className="album">{t?.album || "LOCAL PLAYBACK"}</p>
                    <button
                      className="text-action"
                      onClick={() =>
                        void act({ action: "show", page: "Now playing" })
                      }
                    >
                      OPEN PLAYER <Icon name="external" size={13} />
                    </button>
                  </div>
                </div>
                <div className="progress">
                  <div className="time-row mono">
                    <span>{formatTime(selectedPosition)}</span>
                    <span>
                      {t?.radio ? "LIVE" : formatTime(t?.durationMs ?? 0)}
                    </span>
                  </div>
                  <input
                    aria-label="Playback position"
                    type="range"
                    min={0}
                    max={Math.max(t?.durationMs ?? 0, 1)}
                    value={Math.min(
                      selectedPosition,
                      Math.max(t?.durationMs ?? 0, 1),
                    )}
                    disabled={!canSeek}
                    onChange={(e) => setSeeking(Number(e.target.value))}
                    onPointerUp={(e) =>
                      void act({
                        action: "seek",
                        positionMs: Number(e.currentTarget.value),
                      })
                    }
                    onKeyUp={(e) => {
                      if (
                        [
                          "ArrowLeft",
                          "ArrowRight",
                          "ArrowUp",
                          "ArrowDown",
                          "Home",
                          "End",
                          "PageUp",
                          "PageDown",
                        ].includes(e.key)
                      )
                        void act({
                          action: "seek",
                          positionMs: Number(e.currentTarget.value),
                        });
                    }}
                  />
                </div>
                <div className="transport">
                  <IconButton
                    icon="shuffle"
                    label="Shuffle"
                    active={s?.shuffle}
                    onClick={() => void act({ action: "shuffle" })}
                  />
                  <IconButton
                    icon="previous"
                    label="Previous"
                    onClick={() => void act({ action: "previous" })}
                  />
                  <IconButton
                    icon={s?.playing ? "pause" : "play"}
                    label={s?.playing ? "Pause" : "Play"}
                    large
                    onClick={() => void act({ action: "toggle" })}
                  />
                  <IconButton
                    icon="next"
                    label="Next"
                    onClick={() => void act({ action: "next" })}
                  />
                  <IconButton
                    icon="repeat"
                    label={`Repeat: ${s?.repeat ?? "Off"}`}
                    active={s?.repeat !== "Off"}
                    onClick={() => void act({ action: "repeat" })}
                  />
                </div>
                <div className="lyrics">
                  <div className="label-line">
                    <span className="eyebrow">LIVE LYRICS</span>
                    <span className="mono muted">
                      {s?.lyric ? "SYNCED" : "—"}
                    </span>
                  </div>
                  <strong>{s?.lyric || "No synchronized lyrics"}</strong>
                  <p>
                    {s?.nextLyric || "Open the player for the full lyrics."}
                  </p>
                </div>
                <div className="quick">
                  <button
                    onClick={() =>
                      void act(
                        { action: "show", page: "Recognize" },
                        "Recognition opened on desktop. Start listening there.",
                      )
                    }
                  >
                    <Icon name="scan" />{" "}
                    <span>
                      <strong>Recognize</strong>
                      <small>Identify a song</small>
                    </span>
                    <Icon name="external" size={15} />
                  </button>
                  <button onClick={() => setView("sound")}>
                    <Icon name="sound" />
                    <span>
                      <strong>DSP</strong>
                      <small>{s?.preset || "Sound presets"}</small>
                    </span>
                    <Icon name="external" size={15} />
                  </button>
                </div>
              </>
            )}
            {view === "library" && (
              <>
                <div className="view-title">
                  <div>
                    <p className="eyebrow">YOUR COLLECTION</p>
                    <h2>Library</h2>
                  </div>
                  <span className="number mono">{s?.libraryCount ?? 0}</span>
                </div>
                <label className="search">
                  <Icon name="search" />
                  <input
                    value={query}
                    onChange={(e) => setQuery(e.target.value)}
                    placeholder="Search tracks, artists, albums"
                    aria-label="Search library"
                    maxLength={120}
                  />
                </label>
                <div className="list-header">
                  <span>TRACKS</span>
                  <span>
                    {searching ? "SEARCHING" : `${results.length} RESULTS`}
                  </span>
                </div>
                <div className="list">
                  {results.map((track) => (
                    <TrackRow
                      key={track.id}
                      track={track}
                      current={track.id === t?.id}
                      onPlay={() =>
                        void act(
                          { action: "play", id: track.id },
                          "Playing in desktop",
                        )
                      }
                      onQueue={() =>
                        void act(
                          { action: "enqueue", id: track.id },
                          "Added to queue",
                        )
                      }
                    />
                  ))}
                  {!results.length && !searching && (
                    <p className="empty">
                      No matching tracks. Try another search.
                    </p>
                  )}
                </div>
              </>
            )}
            {view === "queue" && (
              <>
                <div className="view-title">
                  <div>
                    <p className="eyebrow">UP NEXT</p>
                    <h2>Queue</h2>
                  </div>
                  <span className="number mono">{s?.queueCount ?? 0}</span>
                </div>
                <div className="queue-now">
                  <span className="eyebrow">NOW PLAYING</span>
                  <strong>{t?.title || "Nothing playing"}</strong>
                  <span>{t?.artist}</span>
                </div>
                <div className="list-header">
                  <span>PLAY ORDER</span>
                  <span>{s?.queue.length ?? 0} SHOWN</span>
                </div>
                <div className="list">
                  {s?.queue.map((track) => (
                    <TrackRow
                      key={track.id}
                      track={track}
                      current={track.id === t?.id}
                      onPlay={() =>
                        void act({ action: "queue_play", id: track.id })
                      }
                    />
                  ))}
                  {!s?.queue.length && (
                    <p className="empty">Play a track to start a queue.</p>
                  )}
                </div>
              </>
            )}
            {view === "sound" && (
              <>
                <div className="view-title">
                  <div>
                    <p className="eyebrow">DESKTOP AUDIO ENGINE</p>
                    <h2>Sound</h2>
                  </div>
                  <span className="sound-indicator">
                    <Icon name="sound" size={27} />
                  </span>
                </div>
                <div className="sound-card">
                  <span className="eyebrow">OUTPUT</span>
                  <strong>{s?.output || "Windows audio"}</strong>
                  <div className="visualizer" aria-hidden="true">
                    {Array.from({ length: 24 }, (_, i) => (
                      <i
                        key={i}
                        style={{
                          height: `${10 + 90 * (s?.levels[i] ?? 0.1)}%`,
                        }}
                      />
                    ))}
                  </div>
                  <div className="label-line">
                    <span className="eyebrow">VOLUME</span>
                    <span className="mono">
                      {Math.round((volumeDraft ?? s?.volume ?? 0) * 100)}%
                    </span>
                  </div>
                  <input
                    aria-label="Volume"
                    type="range"
                    min={0}
                    max={100}
                    value={Math.round((volumeDraft ?? s?.volume ?? 0) * 100)}
                    onChange={(e) =>
                      setVolumeDraft(Number(e.target.value) / 100)
                    }
                    onPointerUp={(e) =>
                      void act({
                        action: "volume",
                        value: Number(e.currentTarget.value) / 100,
                      })
                    }
                    onKeyUp={(e) =>
                      void act({
                        action: "volume",
                        value: Number(e.currentTarget.value) / 100,
                      })
                    }
                  />
                </div>
                <div className="list-header">
                  <span>SAVED DSP PRESETS</span>
                  <span>{s?.presets.length ?? 0}</span>
                </div>
                <div className="presets">
                  {s?.presets.map((name) => (
                    <button
                      key={name}
                      className={name === s.preset ? "chosen" : ""}
                      onClick={() =>
                        void act({ action: "preset", name }, `Loaded ${name}`)
                      }
                    >
                      <span>{name}</span>
                      <span>{name === s.preset ? "ACTIVE" : "→"}</span>
                    </button>
                  ))}
                  {!s?.presets.length && (
                    <p className="empty">
                      Save a DSP preset in the desktop Studio to use it here.
                    </p>
                  )}
                </div>
                <button
                  className="secondary"
                  onClick={() => void act({ action: "show", page: "Studio" })}
                >
                  OPEN STUDIO <Icon name="external" size={15} />
                </button>
              </>
            )}
          </section>
          <div className="status" role="status">
            {notice || "LOCAL LINK · NO CLOUD"}
          </div>
          <footer>
            <span>
              <Icon name="volume" size={15} />{" "}
              {Math.round((s?.volume ?? 0) * 100)}% · {s?.libraryCount ?? 0}{" "}
              TRACKS
            </span>
            <button
              aria-label="Open desktop player"
              onClick={() => void act({ action: "show", page: "Now playing" })}
            >
              DESKTOP <Icon name="external" size={12} />
            </button>
          </footer>
        </>
      )}
    </main>
  );
}
