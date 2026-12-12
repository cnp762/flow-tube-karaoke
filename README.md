# Flow Karaoke

A fork of [Flow](https://github.com/Flow-Tube/Flow) for TV Box karaoke. The TV plays the music video. Phones on the same Wi-Fi join as a remote in the browser. No phone app to install.

The queue and the room server run on the TV Box. The phone is only a web client.

## Download

TV Box release, Android 8.0 or newer. One APK covers `arm64-v8a` and `armeabi-v7a`.

[flow-karaoke-tvbox-release.apk](apk/flow-karaoke-tvbox-release.apk)

`io.github.aedev.flowkaraoke` · version `0.1.0-karaoke` · signed release build.

Sideload that file on the TV Box. It is not a debug build.

## Screens

Phone remote, same Wi-Fi, no install:

<p>
  <img src="docs/screenshots/remote-search.jpg" width="240" alt="Remote: search songs and add them to the queue">
  &nbsp;
  <img src="docs/screenshots/remote-queue.jpg" width="240" alt="Remote: now playing, queue, play and pause">
</p>

TV: fullscreen video, queue on the left, QR code and room code at the top.

<p>
  <img src="docs/screenshots/tv-display.jpg" width="720" alt="TV: karaoke video, up next, and room QR">
</p>

## Use it

1. Install the APK on a TV Box (Android 8.0 or newer).
2. Open the **Karaoke** tab. The TV plays fullscreen and shows a QR code at the top.
3. Put the phone and the TV Box on the same Wi-Fi. Guest networks that isolate clients will not work.
4. Scan the QR, or open `http://<tv-ip>:8765/r/<room-code>`. You can paste the TV URL or IP if the scan fails.
5. Enter a name (1–24 characters), search, and add songs. Several phones can join one room. Each song shows who added it.

The QR changes when the TV’s IP changes. Leave Karaoke and open it again to refresh the code. After someone has joined and a song is playing, the QR tucks away. Tap the QR icon to pin it again.

## On the TV

- Fullscreen video. Lyrics on screen are the ones already burned into the karaoke video. The app does not fetch a separate lyric track.
- The first song in the queue starts on its own.
- **Up next** shows the thumbnail, title, and who added it. The control bar hides after a few seconds while a song is playing.
- QR and room code sit at the top right. Hide or show them with the eye / QR button.
- Host controls on the TV: **Play / Pause**, **Next**, **Exit karaoke**.
- Search and add songs on the TV itself: the magnifying glass while a song is playing, or the search field when the queue is empty.

## On the phone

The web UI ships inside the app (`remote-web/`). The TV serves it. Queue logic stays on the TV.

- Join with a name. The room-code pill and green dot show that the link is live. If the connection drops, the page says so and you reload to rejoin.
- Search goes through the TV. Queries append “karaoke” by default. Chips: All, Nhạc Trẻ, Bolero, Remix, Song Ca, Nhạc Vàng, Thiếu Nhi, Cách Mạng.
- Voice search appears when the browser exposes speech recognition. See [HTTP on the local network](#http-on-the-local-network).
- **Library**: results and an Add button. The current song and songs already queued are labeled.
- **Queue**: now playing, up next, and a count. Your own songs can move up, move down, or be removed.
- Dock: play / pause, next.
- **Settings**, stored on the phone: TV volume, restart the current song, karaoke-only search, lock controls (blocks play, next, restart, and volume), light vibration, list font size.

## Network

- Same LAN (same SSID / subnet). Ethernet on the TV Box is fine.
- Guest Wi-Fi with **AP / client isolation** cannot open `http://<tv-ip>:8765`.

More detail: [docs/TVBOX-WIFI.md](docs/TVBOX-WIFI.md).

### HTTP on the local network

The join URL is plain `http://` on the TV’s LAN address, for example `http://192.168.1.20:8765/r/C6T3`. That is the link the QR encodes. Private addresses such as `192.168.x.x`, `10.x`, and `172.16.x` stay open in normal phone browsers. Chrome’s default “Always use secure connections” asks before a public site that is still on HTTP, and it leaves these private addresses alone. Safari on iPhone opens them the same way. Search, the queue, and the WebSocket all work on that page.

A public certificate authority will not issue a trusted certificate for a LAN address, because that address is not unique on the internet. The room stays on HTTP so a guest can scan the QR and land in the browser.

A few phones still fail to open the page:

- **Chrome set to warn on every connection, including private sites.** That option is off by default. If the warning appears, tap continue once. Chrome remembers the choice.
- **The QR was opened inside Zalo, Facebook, or Messenger.** Those in-app browsers cannot reach an address inside the house. Copy the link and open it in Chrome or Safari.
- **Guest Wi-Fi that isolates clients.** The URL can be correct and the phone still cannot reach the TV. Use a normal LAN.

Voice search needs a secure page (HTTPS or `localhost`). On this HTTP page the microphone does not run. Typing a search still works.

## Build

JDK and the Android SDK. The Gradle wrapper is in the repo.

```bash
# Phone / emulator (all ABIs)
./gradlew :app:assembleGithubPhoneDebug

# TV Box — armeabi-v7a + arm64-v8a, plus a universal APK
./gradlew :app:assembleGithubTvboxDebug
```

Debug APKs for the TV Box:

`app/build/outputs/apk/githubTvbox/debug/`

- `app-github-tvbox-arm64-v8a-debug.apk` — most TV boxes
- `app-github-tvbox-armeabi-v7a-debug.apk` — 32-bit boxes
- `app-github-tvbox-universal-debug.apk` — both

`applicationId`: `io.github.aedev.flowkaraoke`  
`minSdk`: 26 (Android 8.0)  
`versionName`: `0.1.0-karaoke`

The remote UI (Vite + React) is built into the app assets:

```bash
cd remote-web && npm install && npm run build
```

Output goes to `app/src/main/assets/karaoke-remote/`. The repo already contains a built copy. Rebuild only after changing `remote-web/`.

## Port and API

Default port **8765**. The QR is `http://<ipv4>:8765/r/<roomCode>`.

| Method | Path | Role |
|---|---|---|
| GET | `/health` | TV is up |
| GET | `/room` | Room snapshot |
| POST | `/session` | Create a remote session |
| GET | `/search?q=&karaoke=` | Search videos through the TV |
| POST | `/queue` | Add a song |
| PATCH | `/queue/:id` | Move it (`top`, `up`, `down`) |
| DELETE | `/queue/:id` | Remove it (your song, or the host) |
| POST | `/control` | `toggle`, `next`, `restart`, `vol_up`, `vol_down` |
| GET | `/r/{code}` | Remote page |
| WS | `/ws` | Live room updates |

Layout of the code: [docs/ARCHITECTURE-karaoke.md](docs/ARCHITECTURE-karaoke.md).

## Docs

- [docs/UI-CONTRACT.md](docs/UI-CONTRACT.md) — Display and Remote layout
- [docs/SPEC-backlog.md](docs/SPEC-backlog.md) — acceptance criteria
- [docs/TVBOX-WIFI.md](docs/TVBOX-WIFI.md) — Wi-Fi, QR, kiosk

## License

**GPL-3.0**, inherited from [Flow](https://github.com/Flow-Tube/Flow). See [License](License).

RoomServer is part of the app, so a distributed APK is GPL for Flow Karaoke as a whole. `remote-web/` is MIT on its own. Once those files are packed into the APK assets, they follow the app’s GPL terms.

This is not an official Flow release. Upstream: [Flow-Tube/Flow](https://github.com/Flow-Tube/Flow).
