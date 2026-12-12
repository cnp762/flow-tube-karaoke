# Architecture — Flow Karaoke (LAN-first)

## Topology

```
Phone browser  --HTTP/WS-->  RoomServer (on TV Box)  -->  PlaybackQueue / Media3
                                   |
                                   +--> innertube search proxy
                                   +--> static remote-web assets
```

- **Source of truth:** TV Box process (`KaraokeRoomState` + Flow player queue).
- **Remote:** static SPA served by RoomServer; no queue logic on the phone.
- **No cloud** in MVP.

## Default port

`8765` — encoded in QR as `http://<lan-ip>:8765/r/<roomCode>`.

## API (RoomServer)

| Method | Path | Role |
|---|---|---|
| GET | `/health` | liveness |
| GET | `/room` | room snapshot (code, queue, nowPlaying, remotes, playing, volume) |
| POST | `/session` | create remote session → `{ token, roomCode, displayName }` |
| GET | `/search?q=&karaoke=` | proxy YouTube video search via Display; `karaoke=1` appends ` karaoke` |
| POST | `/control` | session auth; body `{ action: toggle\|next\|restart\|vol_up\|vol_down }` → snapshot |
| POST | `/queue` | add item (auth: session token) |
| PATCH | `/queue/:id` | bump priority (own item or host); `{ action: top\|up\|down }` |
| DELETE | `/queue/:id` | remove (own item or host) |
| GET | `/r/{code}` | remote SPA |
| WS | `/ws` | subscribe; envelope `{ type: "room", room }` (+ ping/pong) |

## Packages

- `io.github.aedev.flow.karaoke` — session, room state, server, bridge, FGS, boot
- `io.github.aedev.flow.ui.tv.karaoke` — Display Compose UI
- `remote-web/` — Vite + React client sources

## GPL note

RoomServer is in-app (GPL). Distributing the APK requires GPL compliance for Flow Karaoke as a whole.
