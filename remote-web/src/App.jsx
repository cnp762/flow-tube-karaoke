import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";

const TOPICS = [
  ["", "All"],
  ["nhạc trẻ", "Nhạc Trẻ"],
  ["bolero trữ tình", "Bolero"],
  ["remix", "Remix"],
  ["song ca", "Song Ca"],
  ["nhạc vàng", "Nhạc Vàng"],
  ["thiếu nhi", "Thiếu Nhi"],
  ["nhạc cách mạng", "Cách Mạng"],
];

function apiBase() {
  if (typeof window === "undefined") return "";
  return `${window.location.protocol}//${window.location.host}`;
}

function roomCodeFromPath() {
  const m = window.location.pathname.match(/\/r\/([^/]+)/i);
  return m?.[1]?.toUpperCase() ?? "";
}

function lsGet(k, d) {
  const v = localStorage.getItem(k);
  return v === null ? d : v;
}

function lsSet(k, v) {
  localStorage.setItem(k, v);
}

async function jsonFetch(path, { method = "GET", body, token } = {}) {
  const headers = { Accept: "application/json" };
  if (body) headers["Content-Type"] = "application/json";
  if (token) headers["X-Session"] = token;
  const res = await fetch(`${apiBase()}${path}`, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = { raw: text };
  }
  if (!res.ok) {
    const err = new Error(data?.error || res.statusText || "request_failed");
    err.status = res.status;
    err.data = data;
    throw err;
  }
  return data;
}

function Icon({ d, size = 18 }) {
  return (
    <svg className="i" viewBox="0 0 24 24" style={{ width: size, height: size }} aria-hidden>
      {d}
    </svg>
  );
}

const IC = {
  mic: <path d="M12 2a3 3 0 0 1 3 3v6a3 3 0 0 1-6 0V5a3 3 0 0 1 3-3z" />,
  micPath: (
    <>
      <rect x="9" y="2" width="6" height="12" rx="3" />
      <path d="M5 11a7 7 0 0 0 14 0M12 18v4" />
    </>
  ),
  search: (
    <>
      <circle cx="10.5" cy="10.5" r="6.5" />
      <path d="M20 20l-4.8-4.8" />
    </>
  ),
  gear: (
    <>
      <circle cx="12" cy="12" r="3" />
      <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06A1.65 1.65 0 0 0 4.68 15a1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06A1.65 1.65 0 0 0 9 4.68a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06A1.65 1.65 0 0 0 19.4 9c.36.62.95 1 1.6 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z" />
    </>
  ),
  x: <path d="M18 6 6 18M6 6l12 12" />,
  plus: <path d="M12 5v14M5 12h14" />,
  check: <path d="M20 6 9 17l-5-5" />,
  up: (
    <>
      <path d="M12 19V5" />
      <path d="m5 12 7-7 7 7" />
    </>
  ),
  down: (
    <>
      <path d="M12 5v14" />
      <path d="m19 12-7 7-7-7" />
    </>
  ),
  del: <path d="M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14" />,
  restart: (
    <>
      <path d="M3 12a9 9 0 1 0 3-6.7L3 8" />
      <path d="M3 3v5h5" />
    </>
  ),
  pause: (
    <>
      <rect x="6" y="5" width="4" height="14" rx="1" fill="currentColor" stroke="none" />
      <rect x="14" y="5" width="4" height="14" rx="1" fill="currentColor" stroke="none" />
    </>
  ),
  play: <path d="M7 4v16l13-8z" fill="currentColor" stroke="none" />,
  next: (
    <>
      <path d="m5 4 10 8-10 8z" fill="currentColor" />
      <path d="M19 5v14" />
    </>
  ),
  list: <path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01" />,
  library: (
    <>
      <path d="M9 18V5l12-2v13" />
      <circle cx="6" cy="18" r="3" />
      <circle cx="18" cy="16" r="3" />
    </>
  ),
};

function MicMark() {
  return (
    <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" strokeWidth="2.1" strokeLinecap="round">
      {IC.micPath}
    </svg>
  );
}

export default function App() {
  const [tab, setTab] = useState("search");
  const [token, setToken] = useState(() => sessionStorage.getItem("fk_token") || "");
  const [displayName, setDisplayName] = useState(() => sessionStorage.getItem("fk_name") || "");
  const [nameDraft, setNameDraft] = useState(() => sessionStorage.getItem("fk_name") || "");
  const [room, setRoom] = useState(null);
  const [query, setQuery] = useState("");
  const [hits, setHits] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [toastMsg, setToastMsg] = useState("");
  const [manualHost, setManualHost] = useState("");
  const [chip, setChip] = useState("");
  const [settingsOpen, setSettingsOpen] = useState(false);
  const [karaokeOnly, setKaraokeOnly] = useState(() => lsGet("fk_karaoke", "1") !== "0");
  const [lock, setLock] = useState(() => lsGet("fk_lock", "0") === "1");
  const [vibrate, setVibrate] = useState(() => lsGet("fk_vib", "1") === "1");
  const [fontLarge, setFontLarge] = useState(() => lsGet("fk_font", "normal") === "large");
  const [draftKaraoke, setDraftKaraoke] = useState(karaokeOnly);
  const [draftLock, setDraftLock] = useState(lock);
  const [draftVib, setDraftVib] = useState(vibrate);
  const [draftFont, setDraftFont] = useState(fontLarge ? "large" : "normal");
  const [listening, setListening] = useState(false);
  const recRef = useRef(null);
  const toastTimer = useRef(null);
  const expectedCode = useMemo(() => roomCodeFromPath(), []);
  const speechOk = typeof window !== "undefined" && !!(window.SpeechRecognition || window.webkitSpeechRecognition);

  const connected = Boolean(token && room && displayName);
  const volume = room?.volume ?? 80;
  const playing = Boolean(room?.playing);
  const now = room?.nowPlaying;

  useEffect(() => {
    document.body.classList.toggle("big", fontLarge);
  }, [fontLarge]);

  const toast = useCallback((msg) => {
    setToastMsg(msg);
    clearTimeout(toastTimer.current);
    toastTimer.current = setTimeout(() => setToastMsg(""), Math.max(1800, msg.length * 55));
  }, []);

  const buzz = useCallback(() => {
    if (vibrate && navigator.vibrate) {
      try {
        navigator.vibrate(12);
      } catch {
        /* ignore */
      }
    }
  }, [vibrate]);

  const clearSession = useCallback((message) => {
    sessionStorage.removeItem("fk_token");
    sessionStorage.removeItem("fk_room");
    setToken("");
    setRoom(null);
    if (message) setError(message);
  }, []);

  const applyRoom = useCallback((snap) => {
    if (!snap) return;
    setRoom(snap);
    if (snap.roomCode) sessionStorage.setItem("fk_room", snap.roomCode);
  }, []);

  const handleAuthError = useCallback(
    (err) => {
      if (err?.status === 401 || err?.message === "unauthorized") {
        clearSession("Session expired after TV restart — join again with the QR on screen.");
        return true;
      }
      return false;
    },
    [clearSession],
  );

  const joinWithName = useCallback(async () => {
    setError("");
    const name = nameDraft.trim().slice(0, 24);
    if (!name) {
      setError("Enter your name to join.");
      return;
    }
    try {
      if (manualHost.trim()) {
        const host = manualHost.trim().replace(/\/$/, "");
        window.location.href = host.startsWith("http") ? host : `http://${host}`;
        return;
      }
      // Drop stale token from a previous room before creating a new session.
      sessionStorage.removeItem("fk_token");
      const snapBefore = await jsonFetch("/room");
      if (expectedCode && snapBefore.roomCode && snapBefore.roomCode !== expectedCode) {
        window.location.replace(`/r/${snapBefore.roomCode}`);
        return;
      }
      const created = await jsonFetch("/session", {
        method: "POST",
        body: { displayName: name },
      });
      sessionStorage.setItem("fk_token", created.token);
      sessionStorage.setItem("fk_name", created.displayName || name);
      sessionStorage.setItem("fk_room", created.roomCode || snapBefore.roomCode || "");
      setToken(created.token);
      setDisplayName(created.displayName || name);
      const snap = await jsonFetch("/room");
      applyRoom(snap);
    } catch (e) {
      setError(
        e.message === "Failed to fetch"
          ? "Cannot reach Display. Same Wi‑Fi required; Guest Wi‑Fi isolation blocks remotes."
          : e.message === "display_name_required"
            ? "Enter your name to join."
            : e.message,
      );
    }
  }, [applyRoom, expectedCode, manualHost, nameDraft]);

  useEffect(() => {
    if (!token || !displayName) return undefined;
    let ws;
    let closed = false;
    async function boot() {
      try {
        const snap = await jsonFetch("/room");
        if (expectedCode && snap.roomCode && snap.roomCode !== expectedCode) {
          clearSession();
          window.location.replace(`/r/${snap.roomCode}`);
          return;
        }
        const remembered = sessionStorage.getItem("fk_room");
        if (remembered && snap.roomCode && remembered !== snap.roomCode) {
          clearSession("TV room restarted — enter your name to join again.");
          return;
        }
        applyRoom(snap);
      } catch (e) {
        if (handleAuthError(e)) return;
        setError(e.message === "Failed to fetch" ? "Display offline or wrong network." : e.message);
        return;
      }
      const proto = window.location.protocol === "https:" ? "wss" : "ws";
      ws = new WebSocket(`${proto}://${window.location.host}/ws`);
      ws.onopen = () => {
        ws.send(JSON.stringify({ type: "session", token }));
      };
      ws.onmessage = (ev) => {
        try {
          const msg = JSON.parse(ev.data);
          if (msg.type === "room" && msg.room) applyRoom(msg.room);
        } catch {
          /* ignore */
        }
      };
      ws.onclose = () => {
        if (!closed) setError((prev) => prev || "Live connection lost — refresh to rejoin.");
      };
    }
    boot();
    return () => {
      closed = true;
      ws?.close();
    };
  }, [applyRoom, clearSession, displayName, expectedCode, handleAuthError, token]);

  async function onSearch(q = query) {
    const term = String(q ?? "").trim();
    setBusy(true);
    setError("");
    setTab("search");
    try {
      const kar = karaokeOnly ? "&karaoke=1" : "";
      const data = await jsonFetch(`/search?q=${encodeURIComponent(term)}${kar}`);
      setHits(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message);
      toast(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function addSong(hit) {
    setBusy(true);
    setError("");
    buzz();
    try {
      const snap = await jsonFetch("/queue", {
        method: "POST",
        token,
        body: {
          videoId: hit.videoId,
          title: hit.title,
          channelName: hit.channelName,
          thumbnailUrl: hit.thumbnailUrl,
          durationSec: hit.durationSec,
        },
      });
      applyRoom(snap);
      toast(`Added: ${hit.title.slice(0, 40)}`);
      setTab("queue");
    } catch (err) {
      if (handleAuthError(err)) return;
      setError(err.message);
      toast(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function removeSong(id) {
    setBusy(true);
    buzz();
    try {
      const snap = await jsonFetch(`/queue/${id}`, { method: "DELETE", token });
      applyRoom(snap);
      toast("Removed");
    } catch (err) {
      if (handleAuthError(err)) return;
      toast(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function moveSong(id, action) {
    setBusy(true);
    buzz();
    try {
      const snap = await jsonFetch(`/queue/${id}`, {
        method: "PATCH",
        token,
        body: { action },
      });
      applyRoom(snap);
    } catch (err) {
      if (handleAuthError(err)) return;
      toast(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function control(action, msg) {
    if (lock) {
      toast("Controls locked — open Settings");
      return;
    }
    buzz();
    try {
      const snap = await jsonFetch("/control", {
        method: "POST",
        token,
        body: { action },
      });
      applyRoom(snap);
      if (msg) toast(msg);
    } catch (err) {
      if (handleAuthError(err)) return;
      toast(err.message);
    }
  }

  function openSettings() {
    setDraftKaraoke(karaokeOnly);
    setDraftLock(lock);
    setDraftVib(vibrate);
    setDraftFont(fontLarge ? "large" : "normal");
    setSettingsOpen(true);
  }

  function saveSettings() {
    setKaraokeOnly(draftKaraoke);
    setLock(draftLock);
    setVibrate(draftVib);
    setFontLarge(draftFont === "large");
    lsSet("fk_karaoke", draftKaraoke ? "1" : "0");
    lsSet("fk_lock", draftLock ? "1" : "0");
    lsSet("fk_vib", draftVib ? "1" : "0");
    lsSet("fk_font", draftFont);
    setSettingsOpen(false);
    buzz();
    toast("Settings saved");
  }

  function startVoice() {
    const SR = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SR) return;
    if (recRef.current) {
      recRef.current.stop();
      return;
    }
    const rec = new SR();
    rec.lang = "vi-VN";
    rec.interimResults = true;
    rec.maxAlternatives = 1;
    let said = "";
    const before = query;
    setListening(true);
    setQuery("");
    rec.onresult = (e) => {
      said = Array.from(e.results)
        .map((r) => r[0].transcript)
        .join("");
      setQuery(said);
    };
    rec.onerror = () => {
      toast("Could not hear clearly — try again");
    };
    rec.onend = () => {
      recRef.current = null;
      setListening(false);
      if (said.trim()) {
        setChip("");
        onSearch(said.trim());
      } else {
        setQuery(before);
      }
    };
    recRef.current = rec;
    try {
      rec.start();
    } catch {
      setListening(false);
      toast("Could not start voice search");
    }
  }

  const queuedIds = useMemo(() => new Set((room?.queue || []).map((q) => q.videoId)), [room]);
  const nowId = now?.videoId;

  if (!connected) {
    return (
      <div className="join" data-enter>
        <div className="mark">
          <MicMark />
        </div>
        <h1 className="brand">
          Flow <em>Karaoke</em>
        </h1>
        <p className="lead">Same Wi‑Fi as the TV. Enter your name to join the room.</p>
        <div className="field">
          <input
            type="text"
            placeholder="Your name"
            maxLength={24}
            value={nameDraft}
            onChange={(e) => setNameDraft(e.target.value)}
            onKeyDown={(e) => e.key === "Enter" && joinWithName()}
          />
          <input
            type="text"
            placeholder="Or paste TV URL / IP:8765"
            value={manualHost}
            onChange={(e) => setManualHost(e.target.value)}
          />
        </div>
        <button className="cta tap" type="button" onClick={joinWithName}>
          Join
        </button>
        {error ? <p className="error">{error}</p> : null}
      </div>
    );
  }

  const statusLabel = room.roomCode ? room.roomCode : "Connected";
  const npLabel = now ? (playing ? "PLAYING" : "PAUSED") : "IDLE";
  const npTitle = now?.title || "Pick a song to start";
  const npSub = now?.channelName || displayName;

  return (
    <div className="shell">
      <header className="header">
        <div className="top">
          <div className="logo">
            <MicMark />
          </div>
          <div className="wordmark">
            Flow <span>Karaoke</span>
          </div>
          <div className="room-pill">
            <span className="dot" />
            <b className="mono">{statusLabel}</b>
          </div>
          <div className="sp" />
          <button className="hbtn tap" type="button" aria-label="Settings" onClick={openSettings}>
            <Icon d={IC.gear} />
            {lock ? <span className="ldot" /> : null}
          </button>
        </div>

        <div className="sbox">
          <form
            className="sfield"
            onSubmit={(e) => {
              e.preventDefault();
              setChip("");
              onSearch(query);
            }}
          >
            <Icon d={IC.search} />
            <input
              className="search-input"
              type="search"
              placeholder={listening ? "Listening…" : "Search title or artist…"}
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              enterKeyHint="search"
              autoComplete="off"
            />
            {query ? (
              <button
                className="clear-btn tap"
                type="button"
                aria-label="Clear"
                onClick={() => setQuery("")}
              >
                <Icon d={IC.x} />
              </button>
            ) : null}
          </form>
          {speechOk ? (
            <button
              className={`micb tap${listening ? " on" : ""}`}
              type="button"
              aria-label="Voice search"
              onClick={startVoice}
            >
              <Icon d={IC.micPath} />
            </button>
          ) : null}
        </div>

        <div className="chips">
          {TOPICS.map(([topic, label]) => (
            <button
              key={label}
              type="button"
              className={`chip tap${chip === topic ? " on" : ""}`}
              onClick={() => {
                setChip(topic);
                setQuery("");
                onSearch(topic);
              }}
            >
              {label}
            </button>
          ))}
        </div>

        <div className="tabs">
          <button
            type="button"
            className={`tab${tab === "search" ? " active" : ""}`}
            onClick={() => setTab("search")}
          >
            <Icon d={IC.library} />
            Library
          </button>
          <button
            type="button"
            className={`tab${tab === "queue" ? " active" : ""}`}
            onClick={() => setTab("queue")}
          >
            <Icon d={IC.list} />
            Queue <span className="pill mono">{room.queue?.length || 0}</span>
          </button>
        </div>
      </header>

      <main className="main">
        {error ? <p className="center" style={{ color: "var(--danger)", padding: "8px" }}>{error}</p> : null}
        {tab === "search" ? (
          busy && !hits ? (
            <div className="center">
              <div className="spin" />
              Searching…
            </div>
          ) : hits === null ? (
            <div className="center">Search or pick a topic to find songs.</div>
          ) : hits.length === 0 ? (
            <div className="center">No songs found</div>
          ) : (
            <>
              <div className="sec">{query.trim() || chip ? `Results` : "Suggestions"}</div>
              {hits.map((hit) => {
                const inQ = queuedIds.has(hit.videoId);
                const isNow = hit.videoId === nowId;
                return (
                  <div key={hit.videoId} className={`row${isNow ? " now" : ""}`}>
                    <img className="thumb" src={hit.thumbnailUrl || ""} alt="" loading="lazy" />
                    <div className="info">
                      <div className="t">{hit.title}</div>
                      <div className="c">{hit.channelName}</div>
                      {isNow ? <span className="tag next">SINGING</span> : null}
                      {!isNow && inQ ? <span className="tag q">IN QUEUE</span> : null}
                    </div>
                    <button
                      className={`pick tap${inQ ? " done" : ""}`}
                      type="button"
                      disabled={busy}
                      onClick={() => addSong(hit)}
                    >
                      <Icon d={inQ ? IC.check : IC.plus} size={16} />
                      {inQ ? "Added" : "Add"}
                    </button>
                  </div>
                );
              })}
            </>
          )
        ) : (
          <>
            {now ? (
              <>
                <div className="sec">Now playing</div>
                <div className="row now">
                  <img className="thumb" src={now.thumbnailUrl || ""} alt="" />
                  <div className="info">
                    <div className="t">{now.title}</div>
                    <div className="c">{playing ? "Playing" : "Paused"}{now.channelName ? ` · ${now.channelName}` : ""}</div>
                  </div>
                </div>
              </>
            ) : null}
            <div className="sec">Up next · {room.queue?.length || 0}</div>
            {(room.queue || []).length === 0 ? (
              <div className="center">Queue is empty — search and add a song.</div>
            ) : (
              (room.queue || []).map((item, i) => {
                const mine = item.addedBySession === token;
                return (
                  <div key={item.id} className={`row${i === 0 ? " now" : ""}`}>
                    <div className={`num mono${i === 0 ? " first" : ""}`}>{i + 1}</div>
                    <div className="info">
                      <div className="t">
                        {item.title}
                        {i === 0 ? <span className="tag next">NEXT</span> : null}
                      </div>
                      <div className="c">
                        {item.addedByName ? `by ${item.addedByName}` : item.channelName}
                      </div>
                    </div>
                    {mine ? (
                      <>
                        <button
                          className="ib2 tap"
                          type="button"
                          disabled={busy || i === 0}
                          aria-label="Move up"
                          onClick={() => moveSong(item.id, "up")}
                        >
                          <Icon d={IC.up} />
                        </button>
                        <button
                          className="ib2 tap"
                          type="button"
                          disabled={busy || i >= (room.queue?.length || 0) - 1}
                          aria-label="Move down"
                          onClick={() => moveSong(item.id, "down")}
                        >
                          <Icon d={IC.down} />
                        </button>
                        <button
                          className="ib2 del tap"
                          type="button"
                          disabled={busy}
                          aria-label="Remove"
                          onClick={() => removeSong(item.id)}
                        >
                          <Icon d={IC.del} />
                        </button>
                      </>
                    ) : null}
                  </div>
                );
              })
            )}
          </>
        )}
      </main>

      <div className="dock">
        {lock ? (
          <div className="lockov" onClick={openSettings} role="presentation">
            <b>Controls locked</b>
            <span>Open Settings to unlock transport</span>
          </div>
        ) : null}
        <div className="np">
          <div className={`eq${playing && now ? "" : " paused"}`} aria-hidden>
            <i />
            <i />
            <i />
            <i />
          </div>
          <div className="info">
            <div className="lbl">{npLabel}</div>
            <div className="nt">{npTitle}</div>
            <div className="na">{npSub}</div>
          </div>
          <button
            className="play tap"
            type="button"
            aria-label="Play or pause"
            onClick={() => control("toggle")}
          >
            <Icon d={playing ? IC.pause : IC.play} size={22} />
          </button>
          <button
            className="nextb tap"
            type="button"
            aria-label="Next"
            onClick={() => control("next", "Skipped")}
          >
            <Icon d={IC.next} size={22} />
          </button>
        </div>
      </div>

      {settingsOpen ? (
        <div
          className="sheet"
          onClick={(e) => {
            if (e.target === e.currentTarget) setSettingsOpen(false);
          }}
        >
          <div className="panel">
            <div className="grab" />
            <div className="ph">
              <Icon d={IC.gear} />
              <h3>Settings</h3>
              <button className="x tap" type="button" aria-label="Close" onClick={() => setSettingsOpen(false)}>
                <Icon d={IC.x} />
              </button>
            </div>
            <div className="opt" style={{ flexDirection: "column", alignItems: "stretch" }}>
              <div className="info">
                <div className="t">Your name</div>
                <div className="c">Shown on the TV and in the queue. Set when you join.</div>
              </div>
              <input className="nameIn" value={displayName} readOnly />
            </div>
            <div className="opt" style={{ flexDirection: "column", alignItems: "stretch", gap: 10 }}>
              <div className="info">
                <div className="t">Volume</div>
                <div className="c">TV output level</div>
              </div>
              <div className="volc">
                <button type="button" className="tap" aria-label="Volume down" onClick={() => control("vol_down")}>
                  −
                </button>
                <div className="vmid">
                  <div className="vtop">
                    <span>Vol</span>
                    <b className="mono">{volume}%</b>
                  </div>
                  <div className="vbar">
                    <div style={{ "--vol": volume / 100 }} />
                  </div>
                </div>
                <button type="button" className="tap" aria-label="Volume up" onClick={() => control("vol_up")}>
                  +
                </button>
              </div>
            </div>
            <button
              className="opt tap"
              type="button"
              style={{ width: "100%", textAlign: "left" }}
              onClick={() => {
                if (!now) {
                  toast("Nothing playing");
                  return;
                }
                if (!window.confirm(`Restart “${now.title.slice(0, 50)}” from the start?`)) return;
                control("restart", "Restarted");
              }}
            >
              <div className="info">
                <div className="t">Restart song</div>
                <div className="c">Play current track from the beginning</div>
              </div>
              <Icon d={IC.restart} />
            </button>
            <label className="opt">
              <div className="info">
                <div className="t">Karaoke-only search</div>
                <div className="c">Append “karaoke” to search queries</div>
              </div>
              <input type="checkbox" checked={draftKaraoke} onChange={(e) => setDraftKaraoke(e.target.checked)} />
            </label>
            <label className="opt">
              <div className="info">
                <div className="t">Lock controls</div>
                <div className="c">Block play, next, restart, and volume</div>
              </div>
              <input type="checkbox" checked={draftLock} onChange={(e) => setDraftLock(e.target.checked)} />
            </label>
            <label className="opt">
              <div className="info">
                <div className="t">Haptic feedback</div>
                <div className="c">Light vibration on actions</div>
              </div>
              <input type="checkbox" checked={draftVib} onChange={(e) => setDraftVib(e.target.checked)} />
            </label>
            <div className="opt">
              <div className="info">
                <div className="t">List font size</div>
                <div className="c">Larger titles in Library and Queue</div>
              </div>
              <div className="seg">
                <button
                  type="button"
                  className={draftFont === "normal" ? "on" : ""}
                  onClick={() => setDraftFont("normal")}
                >
                  Standard
                </button>
                <button
                  type="button"
                  className={draftFont === "large" ? "on" : ""}
                  onClick={() => setDraftFont("large")}
                >
                  Large
                </button>
              </div>
            </div>
            <button className="save tap" type="button" onClick={saveSettings}>
              Save
            </button>
          </div>
        </div>
      ) : null}

      <div className={`toast${toastMsg ? " show" : ""}`}>{toastMsg}</div>
    </div>
  );
}
