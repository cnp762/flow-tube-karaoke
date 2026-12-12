# UI contract — Flow Karaoke

## Design system

| Layer | Source |
|---|---|
| Features / IA / composition | ISBOX Display + Remote pattern |
| Paint (color, type, controls) | Flow Material 3 Expressive / TV theme |
| Branding | **Flow Karaoke** only — never ISBOX marks |

## Navigation

- **Karaoke** is a primary tab (`FlowTab.Karaoke`), toggleable in **Settings → Navigation Bar**.
- Defaults: Karaoke **on**; Music and Shorts **off** (Home / Subscriptions / Library unchanged).
- Opening Karaoke shows immersive Display (no bottom bar / rail chrome while active).

## Display (TV) — ISBOX composition

1. **Layer MV** — full-bleed Media3 `VideoPlayerSurface` only (no full `TvPlayerScreen` chrome).
2. **Layer Up-next** — always-on translucent queue panel (~**80%** opacity / `alpha = 0.80`), thumb + title, ~5–7 rows, “by {name}” when known; narrow (~40% width, max ~400dp), bottom-start.
3. **Layer Remotes** — when ≥1 remote present: list of **display names**.
4. **Layer QR** — always **small** (~128dp), bottom-end corner (toggle hide still available):
   - Room code + Flow Karaoke wordmark / join URL
   - Newcomers scan while MV plays (no large centered QR)
5. **Layer Now-playing** — subtle title when a song is active.
6. Host transport (play/next/exit): secondary text actions only.

## Remote (web)

Composition (max-width ~480px, safe-area):

1. **Join** — name required (optional TV URL) → session.
2. **Header** — Flow Karaoke wordmark, room-code pill, settings.
3. **Search** — query + topic chips + optional voice; proxied `GET /search` (`karaoke=1` appends “ karaoke”).
4. **Tabs** — Library / Queue (live count).
5. **Add** — `POST /queue` with `videoId` + title/meta.
6. **Queue manage** — own songs: **Up / Down / Remove** (`PATCH` `up|down|top`, `DELETE`).
7. **Dock** — now-playing + Play/Pause, Next, Restart, volume; `POST /control` `{ action }`.
8. **Settings (local)** — karaoke-only, control lock, vibrate, font size.
9. Temporary session; multi-client; WS presence.
10. Flow dark M3 tokens; brand Flow Karaoke; clear offline / Display unreachable copy.

## Presence

- `POST /session` requires `{ displayName }` (1–24 chars).
- WS hello `{ type: "session", token }` marks remote **present**.
- WS close marks absent.
