# Flow Karaoke

A fork of [Flow](https://github.com/Flow-Tube/Flow) for karaoke on Android. One device plays the video fullscreen. Other phones on the same Wi-Fi join as a remote in the browser, with no app to install.

The queue and the room server run on the device that has this APK. That device can be a phone, a tablet, or a TV box.

## Download

Signed release for Android 8.0 or newer. The same APK runs on phones, tablets, and TV boxes. It includes `arm64-v8a` and `armeabi-v7a`.

[flow-karaoke-release.apk](apk/flow-karaoke-release.apk)

`io.github.aedev.flowkaraoke` · version `0.1.2-karaoke` · signed release build. The in-app updater checks [this repo's releases](https://github.com/cnp762/flow-tube-karaoke/releases), not Flow. A release is newer only when its tag is above the installed version, and the asset is named `flow-karaoke-release.apk`.

Sideload that file on the phone, tablet, or TV box that should show the video. It is not a debug build.

## Screens

Phone remote, same Wi-Fi, no install:

<p>
  <img src="docs/screenshots/remote-search.jpg" width="240" alt="Remote: search songs and add them to the queue">
  &nbsp;
  <img src="docs/screenshots/remote-queue.jpg" width="240" alt="Remote: now playing, queue, play and pause">
</p>

Display on a phone, tablet, or TV box: fullscreen video, queue on the left, QR code and room code at the top.

<p>
  <img src="docs/screenshots/tv-display.jpg" width="720" alt="Display: karaoke video, up next, and room QR">
</p>

## Use it

1. Install the APK on the phone, tablet, or TV box that will show the video (Android 8.0 or newer).
2. Open the **Karaoke** tab. That device plays fullscreen and shows a QR code at the top.
3. Put the display and the remote phones on the same Wi-Fi. Guest networks that isolate clients will not work.
4. Scan the QR, or open `http://<display-ip>:8765/r/<room-code>`. You can paste the display URL or IP if the scan fails.
5. Enter a name (1–24 characters), search, and add songs. Several phones can join one room. Each song shows who added it.

The QR changes when the display’s IP changes. Leave Karaoke and open it again to refresh the code. After someone has joined and a song is playing, the QR tucks away. Tap the QR icon to pin it again.

## On the display

The screen below is the same on a phone, a tablet, and a TV box.

- Fullscreen video. Lyrics on screen are the ones already burned into the karaoke video. The app does not fetch a separate lyric track.
- The first song in the queue starts on its own.
- **Up next** shows the thumbnail, title, and who added it. The control bar hides after a few seconds while a song is playing.
- QR and room code sit at the top right. Hide or show them with the eye / QR button.
- Host controls on the display: **Play / Pause**, **Next**, **Exit karaoke**.
- Search and add songs on the display itself: the magnifying glass while a song is playing, or the search field when the queue is empty.

## On the phone

The web UI ships inside the app (`remote-web/`). The display serves it. Queue logic stays on the device running the APK.

- Join with a name. The room-code pill and green dot show that the link is live. If the connection drops, the page says so and you reload to rejoin.
- Search goes through the display. Queries append “karaoke” by default. Chips: All, Nhạc Trẻ, Bolero, Remix, Song Ca, Nhạc Vàng, Thiếu Nhi, Cách Mạng.
- Voice search appears when the browser exposes speech recognition. See [HTTP on the local network](#http-on-the-local-network).
- **Library**: results and an Add button. The current song and songs already queued are labeled.
- **Queue**: now playing, up next, and a count. Your own songs can move up, move down, or be removed.
- Dock: play / pause, next.
- **Settings**, stored on the phone: display volume, restart the current song, karaoke-only search, lock controls (blocks play, next, restart, and volume), light vibration, list font size.

## Network

- Same LAN (same SSID / subnet). Ethernet on a TV box is fine.
- Guest Wi-Fi with **AP / client isolation** cannot open `http://<display-ip>:8765`.

More detail: [docs/TVBOX-WIFI.md](docs/TVBOX-WIFI.md).

### HTTP on the local network

The join URL is plain `http://` on the display’s LAN address, for example `http://192.168.1.20:8765/r/C6T3`. That is the link the QR encodes. Private addresses such as `192.168.x.x`, `10.x`, and `172.16.x` stay open in normal phone browsers. Chrome’s default “Always use secure connections” asks before a public site that is still on HTTP, and it leaves these private addresses alone. Safari on iPhone opens them the same way. Search, the queue, and the WebSocket all work on that page.

A public certificate authority will not issue a trusted certificate for a LAN address, because that address is not unique on the internet. The room stays on HTTP so a guest can scan the QR and land in the browser.

A few phones still fail to open the page:

- **Chrome set to warn on every connection, including private sites.** That option is off by default. If the warning appears, tap continue once. Chrome remembers the choice.
- **The QR was opened inside Zalo, Facebook, or Messenger.** Those in-app browsers cannot reach an address inside the house. Copy the link and open it in Chrome or Safari.
- **Guest Wi-Fi that isolates clients.** The URL can be correct and the phone still cannot reach the display. Use a normal LAN.

Voice search needs a secure page (HTTPS or `localhost`). On this HTTP page the microphone does not run. Typing a search still works.

## Build

JDK and the Android SDK. The Gradle wrapper is in the repo.

```bash
# Phone / emulator (all ABIs)
./gradlew :app:assembleGithubPhoneDebug

# Phones, tablets, and TV boxes — armeabi-v7a + arm64-v8a, plus a universal APK
./gradlew :app:assembleGithubTvboxRelease
```

The file linked above is that universal release. It is the build to install on a phone, tablet, or TV box.

Debug APKs, if you need them, land in:

`app/build/outputs/apk/githubTvbox/debug/`

- `app-github-tvbox-arm64-v8a-debug.apk` — most phones, tablets, and TV boxes
- `app-github-tvbox-armeabi-v7a-debug.apk` — 32-bit ARM devices
- `app-github-tvbox-universal-debug.apk` — both

`applicationId`: `io.github.aedev.flowkaraoke`  
`minSdk`: 26 (Android 8.0)  
`versionName`: `0.1.2-karaoke`

The remote UI (Vite + React) is built into the app assets:

```bash
cd remote-web && npm install && npm run build
```

Output goes to `app/src/main/assets/karaoke-remote/`. The repo already contains a built copy. Rebuild only after changing `remote-web/`.

## Port and API

Default port **8765**. The QR is `http://<ipv4>:8765/r/<roomCode>`.

| Method | Path | Role |
|---|---|---|
| GET | `/health` | Display is up |
| GET | `/room` | Room snapshot |
| POST | `/session` | Create a remote session |
| GET | `/search?q=&karaoke=` | Search videos through the display |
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
