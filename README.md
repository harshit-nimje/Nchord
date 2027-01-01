<div align="center">

# Nchord

**A Nothing OS–styled music player for Android.**
Ad-free full-length streaming · offline downloads · lossless audio · time-synced lyrics · a taste profile that learns you.

[![Latest release](https://img.shields.io/github/v/release/harshit-nimje/Nchord?label=release&color=e10600)](https://github.com/harshit-nimje/Nchord/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/harshit-nimje/Nchord/total?color=e10600)](https://github.com/harshit-nimje/Nchord/releases)
[![License](https://img.shields.io/github/license/harshit-nimje/Nchord?color=e10600)](LICENSE)
![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)

[**⬇ Download the APK**](https://github.com/harshit-nimje/Nchord/releases/latest) · [Release notes](RELEASE_NOTES.md)

</div>

---

## Screenshots

### Home & Search
| Home | Search |
| :---: | :---: |
| <img src="screenshots/01-home.png" width="280" alt="Nchord home screen with dot-matrix greeting, source tabs and Picked for you"> | <img src="screenshots/02-search.png" width="280" alt="Nchord search screen with Top Result card and playlist row"> |

### Now playing
| Artwork | Lyrics | Artwork (colour field) |
| :---: | :---: | :---: |
| <img src="screenshots/03-player-artwork.png" width="260" alt="Now playing artwork view with circular cover and blue dot field"> | <img src="screenshots/04-player-lyrics.png" width="260" alt="Time-synced lyrics view with live highlighted line and sync offset buttons"> | <img src="screenshots/05-player-artwork-colour.png" width="260" alt="Now playing artwork view with cover art ring and gold dot field"> |

### Library
| Library |
| :---: |
| <img src="screenshots/06-library.png" width="280" alt="Library with Playlists, Downloads, Saved, Recent tabs and pinned playlists"> |

### Swipe, stats & Studio
| Swipe | Swipe stats | Studio |
| :---: | :---: | :---: |
| <img src="screenshots/07-swipe.png" width="260" alt="Swipe screen with stacked taste cards, Like heart and confidence score"> | <img src="screenshots/08-swipe-stats.png" width="260" alt="Swipe stats: swipes, liked/mid/nope split, confidence, when you like things, genres"> | <img src="screenshots/09-studio.png" width="260" alt="Studio screen with listening minutes ring, plays, artists, day streak and artist list"> |

---

## What is Nchord?

Nchord is a music player built around the **Nothing OS** look: a pure-black canvas with a dot-grid backdrop, dot-matrix type, pill controls, one red accent, and a Glyph-style dot visualiser that reacts to the music in real time. Under that sits a full playback engine — streaming from the sources you pick, downloading to the phone, and playing local files — with no ads, no interruptions, and no account to create.

---

## Features

- **Ad-free full-length streaming** — every track plays to the end, with no ads, no 30-second previews and no sign-in wall.
- **Download songs for offline** — save a track into the in-app vault once and play it on airplane mode, with the download ring shown right on the track row.
- **High-quality audio, your call** — pick the tier in Studio: *Data Saver* (64–96 kbps Opus / HE-AAC), *YouTube Music Normal* (128–160 kbps), *High Quality Master* (256–320 kbps AAC) or **Lossless FLAC**. The player reports what the stream actually gave you, and supports bit-perfect USB DAC output.
- **Equaliser, spatial widening and loudness levelling** — a real DSP chain (EQ → spatial → loudness) with a fidelity score that tells you what the path is really delivering.
- **Time-synced lyrics** — LRCLIB LRC lyrics scroll line by line with the live line highlighted in the player, and a ±0.5 s nudge when a track's timing is off.
- **Taste profile and Swipe** — swipe through songs (like / mid / nope) and Nchord builds a taste profile from your swipes, your listening and your completion. That profile drives *Picked for you*, confidence scores, genre and time-of-day insight, and the recommendations on the home screen.
- **Studio stats** — minutes played, plays, artists, day streak, a "who you played" ring and your listening by the hour.
- **Search that finds the real song** — a canonical *Top Result* card separates the original master from remixes, sped-ups and duplicates, and you can flip between YouTube Music, Spotify and your own sources.
- **Your playlists, everywhere** — Spotify OAuth (your own client ID, no bundled keys), YouTube Music / Spotify playlist import from a link, Liked Songs, offline downloads and local files in one Library.
- **Nothing-styled everywhere** — dot-matrix type, dot-grid backdrop, pill tab bar, frosted mini player, Glyph Matrix FFT visualiser and a 144 Hz display engine (`144 Hz MAX` / `ADAPTIVE` / `60 Hz ECO`) on phones that can do it.
- **Last.fm scrobbling**, a sleep timer, and a queue you can reorder and prioritise.

---

## Install

1. Open [**Releases**](https://github.com/harshit-nimje/Nchord/releases/latest) and download `Nchord-vX.Y.Z-release.apk`.
2. Open the file on your phone and allow installs from that app when Android asks.
3. That's it — no account, no subscription. Optional: connect Spotify, Last.fm or a custom source later in settings.

Requires Android 7.0 (API 24) or newer. Every release is signed with the same permanent key, so updates install over the previous version without losing your library or downloads.

---

## Where the music comes from

| Source | What it gives you |
| :--- | :--- |
| **YouTube Music** (via Piped) | Full-length tracks at your chosen quality, ad-free |
| **Spotify** | Your library and playlists through your own OAuth client ID |
| **JioSaavn** | Extra catalogue and high-bitrate masters |
| **Local files** | Music already on your phone |
| **Lossless / Hi-Res** | 24-bit / 96 kHz FLAC where the source has it |

Nchord ships with **no API keys**. Anything that needs one (Spotify, Last.fm, a custom Piped instance) is something you connect yourself, and the token stays on the device.

---

## Build from source

```bash
git clone https://github.com/harshit-nimje/Nchord.git
cd Nchord
cp .env.example .env        # optional: LASTFM_API_KEY, LASTFM_SHARED_SECRET
./gradlew :app:assembleDebug
```

Built with **Kotlin**, **Jetpack Compose (Material 3)**, **Media3 / ExoPlayer**, **Room**, **DataStore**, **OkHttp / Retrofit**.

---

## Releasing (maintainers)

Android requires every version of the app to be signed with the **same permanent key** — otherwise updates fail with `INSTALL_FAILED_UPDATE_INCOMPATIBLE` and users have to uninstall.

**One-time setup**

1. **Settings → Actions → General → Workflow permissions** → *Read and write permissions* (lets `GITHUB_TOKEN` publish releases).
2. Generate the signing key — never commit the `.jks`:

   ```bash
   bash scripts/generate-release-keystore.sh
   # or push the secrets straight to GitHub with gh:
   bash scripts/generate-release-keystore.sh --push-secrets <your-username>/<your-repo>
   ```

   Windows: `powershell -ExecutionPolicy Bypass -File .\scripts\generate-release-keystore.ps1`

   Back up `nchord-upload-key.jks` and the printed passwords, then add them as repository secrets:

   | Secret | Required | Purpose |
   | :--- | :--- | :--- |
   | `RELEASE_KEYSTORE_BASE64` | Yes | Base64 of `nchord-upload-key.jks` (alias `upload`) |
   | `STORE_PASSWORD` | Yes | Keystore password |
   | `KEY_PASSWORD` | Yes | Key password for alias `upload` |
   | `LASTFM_API_KEY` | Optional | Last.fm scrobbling |
   | `LASTFM_SHARED_SECRET` | Optional | Last.fm scrobbling |

**Every release**

1. Bump `versionCode` (must increase) and `versionName` in `app/build.gradle.kts`.
2. Commit, then tag and push:

   ```bash
   git tag v4.2.4
   git push origin main --tags
   ```

3. The **NChord CI · Build, Test & Release** workflow runs the unit tests, builds the signed release APK, verifies its certificate with `apksigner` and publishes `Nchord-vX.Y.Z-release.apk` with `SHA256SUMS.txt` to a GitHub Release.

> Never commit `.env` or `.jks` files. Any key injected into `BuildConfig` at build time is readable inside the APK, so Nchord ships with zero bundled developer keys.

---

## Credits & licence

Nchord is licensed under the **GNU GPL v3.0** — see [LICENSE](LICENSE).

The audio engine is derived from [Auris](https://github.com/OreoMuncher45/Auris) (GPL-3.0), a community fork of [BitChord](https://github.com/TeamBitChord/BitChord) (GPL-3.0). The Nothing-style UI, library, lyrics, glyph and settings code is Nchord's own. See [NOTICE](NOTICE) for the full list of ported files, and [FONT-LICENSE.txt](FONT-LICENSE.txt) for the bundled dot-matrix typeface (SIL Open Font License 1.1).
