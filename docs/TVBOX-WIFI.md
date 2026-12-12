# TV Box / Wi‑Fi notes

## Requirements

- Phone and TV Box on the **same LAN** (same SSID / subnet).
- Guest Wi‑Fi with **AP / client isolation** will fail (phone cannot open `http://tv-ip:8765`).
- Prefer 2.4/5 GHz private LAN; Ethernet on the box is fine (`eth0` preferred by `LanAddress` ranking when physical).

## QR

QR encodes `http://<ipv4>:8765/r/<roomCode>`. If the IP changes (Wi‑Fi roam), reopen Karaoke mode so the QR refreshes.

## Build target

```bash
./gradlew :app:assembleGithubTvboxDebug
```

ABIs: `armeabi-v7a`, `arm64-v8a`. minSdk **26** (Android 8).

## Kiosk

- Leanback launcher: existing `TvActivity`.
- Optional HOME: `KaraokeHomeAlias` activity-alias (disabled by default).
- Boot: `KaraokeBootReceiver` starts MainActivity with karaoke extra when enabled in prefs.
