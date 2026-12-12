# Flow Karaoke

Fork of [Flow](https://github.com/Flow-Tube/Flow) for TV Box karaoke: **Display on the box** + **web remote on phones** over the same Wi‑Fi.

## License

**GPL-3.0** (inherited from Flow). See [License](License). The in-app RoomServer is part of the GPL app. The `remote-web/` client sources are MIT unless linked into the APK assets (then distributed under the app’s GPL terms).

## Product rules

- **Features / layout:** ISBOX-style Display + Remote (fullscreen MV, large QR, queue HUD; remote join → search → queue).
- **Visual style:** Flow Material 3 (theme / TV tokens).
- **Queue + HTTP/WS server:** run on the TV Box only. Phones are browser clients.

## Build

```bash
# Phone / emulator (all ABIs)
./gradlew :app:assembleGithubPhoneDebug

# TV Box APK (armeabi-v7a + arm64-v8a only)
./gradlew :app:assembleGithubTvboxDebug
```

Remote UI sources: `remote-web/`. Build into app assets:

```bash
cd remote-web && npm install && npm run build
```

## Docs

- [docs/SPEC-backlog.md](docs/SPEC-backlog.md)
- [docs/ARCHITECTURE-karaoke.md](docs/ARCHITECTURE-karaoke.md)
- [docs/UI-CONTRACT.md](docs/UI-CONTRACT.md)
- [docs/TVBOX-WIFI.md](docs/TVBOX-WIFI.md)

Repo README: [README.md](README.md). Upstream Flow: [Flow-Tube/Flow](https://github.com/Flow-Tube/Flow).
