# Flow Karaoke — SPEC backlog

Acceptance criteria for Display (D) and Remote (R). UI: ISBOX feature layout, Flow visual style. App name: **Flow Karaoke**.

## Display

| ID | Feature | Acceptance |
|---|---|---|
| D1 | Fullscreen karaoke play | TV plays YouTube MV fullscreen via Flow Media3 surface (no full player chrome in karaoke mode); auto-plays queue head |
| D2 | QR phòng | Always **small** (~128dp) bottom-end (toggle hide ok); URL `http://<tv-ip>:8765/r/<roomCode>`; refresh IP on network change |
| D3 | Queue realtime LAN | WS broadcasts queue; accepts add from remote; plays in order |
| D4 | Transport controls | Play/pause/next/skip; host can reorder/remove on Display (host reorder UI later); remotes via `POST /control` |
| D5 | Room status HUD | Now playing; **always-on up-next** panel (~80% opacity); **remotes listed by display name** when present |
| D6 | Kiosk / Home | Optional HOME launcher alias + boot start (`KaraokeBootReceiver`) |
| D7 | Overlay / keep-awake | Keep screen on while karaoke mode; FGS holds RoomServer |

## Remote (web)

| ID | Feature | Acceptance |
|---|---|---|
| R1 | Join QR/code | Open QR URL or enter IP+code on same Wi‑Fi; **display name required** before session |
| R2 | Session tạm | Session token + name; WS presence marks remote online; ends on tab close / room reset |
| R3 | Search | Search proxied through Display innertube — remote does not extract / scrape youtube.com; chips + optional voice; karaoke-only flag |
| R4 | Add to queue | POST `videoId` + title/meta → Display queue |
| R5 | View queue | Live list + now playing over WS; show “by {name}” |
| R6 | Queue manage | Own songs: **move up / down / delete**; Display host full control |
| R7 | Multi remote | Multiple browsers in one room; each shown by name on Display |
| R8 | QR security | Short room code + session token; LAN bind only |
| R9 | Transport dock | Play/pause, next, restart, volume via `POST /control`; local control lock |
| R10 | Shell UI | ISBOX IA (header/search/chips/tabs/dock/settings); Flow M3 paint; brand Flow Karaoke only |
