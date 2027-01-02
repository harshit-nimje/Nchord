# NChord

Nothing-OS-styled music player for Android: Kotlin + Jetpack Compose, one Activity, one ViewModel.
Package `com.aistudio.nothingchord.vxqrlp` (namespace `com.example`), minSdk 24, compile/target 36.
Kotlin 2.2.10, AGP 9.1.1, Compose BOM 2024.09.00, Room 2.7, DataStore, Media3 1.11, Coil 2.7, Moshi (KSP), Retrofit.

## Build and test

```bash
gradle :app:testDebugUnitTest :app:assembleRelease --console=plain   # exactly what CI runs
gradle :app:testDebugUnitTest --tests "com.example.SwipeModelTest"  # one class
```

There is no `gradlew` (only `gradle/wrapper/gradle-wrapper.properties`, Gradle 9.3.1) — CI installs Gradle itself.
Tests: `app/src/test/java/com/example/` — `ExampleRobolectricTest.kt` (Robolectric, `@Config(sdk = [36])`), `ExampleUnitTest.kt`, `SwipeModelTest.kt`.

CI: `.github/workflows/nchord-ci.yml`. It runs on **tags `v*`, PRs to main, and manual dispatch — a push to main runs nothing**.
A tag run stamps `versionCode`/`versionName` from the tag (code = `1000000 + major*10000 + minor*100 + patch`) and publishes
`Nchord-<tag>-release.apk` + `SHA256SUMS.txt` to a GitHub Release. Signing comes from repo secrets
`RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD` (keystore alias `upload`; the CI step tolerates 1-3 stray
base64 chars at either end). `.env` is built from `.env.example`; `LASTFM_API_KEY` / `LASTFM_SHARED_SECRET` are optional
and end up in `BuildConfig` — anything starting with `YOUR_` counts as unset (`ScrobblerEngine.hasConfiguredLastFmApiKey`).

Release = bump `versionName` + `versionCode` in `app/build.gradle.kts`, commit, push main, `git tag vX.Y.Z`, push the tag.

## Where things live

| Path | What it holds |
| --- | --- |
| `ui/NothingChordApp.kt` | Root composable: a `when (activeTab)` over `NothingTab` (no NavHost), frosted dock, account/settings overlay, all callbacks passed to screens |
| `ui/NothingChordViewModel.kt` | The single ViewModel (~2.8k lines): playback, library, swipe deck, settings, update check |
| `ui/NothingUiState.kt` | `NothingUiState`, `NothingTab` (HOME, SEARCH, LIBRARY, SWIPE, SOURCES), filters |
| `ui/screens/*` | One file per screen: `SwipeScreen`, `PlayerDeckScreen`, `SourcesAndGlyphScreen` (settings), `DiscoverScreen`, `SearchScreen`, `LibraryScreen`, `CollectionDetailScreen`, `InsightsScreen`, `StudioScreen`, `NothingOnboardingScreen` |
| `ui/components/*` | Shared UI: `NothingDesignComponents`, `NothingTrackSheets`, `EqualizerSheet`, `NothingParticleSystem` |
| `ui/theme/*` | `GeistFontFamily` (body), `NdotFontFamily` (dot matrix display), `MonoFontFamily`, `GroteskFontFamily`, `LyricsFontFamily` |
| `domain/*` | Pure logic, no Android: `SwipeModel` (taste model, singleton `SwipeModel.shared`), `TasteAndSearchRankingEngine`, `HomeTilesBuilder`, `InsightsBuilder`, `OnRepeat`, `VibeQuery`, `WordLyrics` |
| `data/local/*` | Room DB `nothing_chord_vault.db` (v5, `MIGRATION_3_4`, `MIGRATION_4_5`), `NothingPreferencesStore` (DataStore → `GlyphSettings`), `SwipeStore` (SharedPreferences `swipe_model`), `HomeCache`, `InAppDownloadManager` |
| `data/remote/*` | `PlaybackSources`, `FullStreamEngine`, `PreviewApi` (swipe deck), `ScrobblerEngine` (Last.fm / ListenBrainz), `SpotifyApis`, `OpenMusicApis`, `NetworkModule` |
| `player/*` | `NothingAudioEngine`, `PreviewPlayer` (swipe card preview), `NothingMediaPlaybackService`, `TrackAnalyzer`, `LocalAudioStreamProxy` |
| `audio/*` | DSP: equalizer, loudness, spatial, routing, PCM |
| `data/model/MusicModels.kt` | `TrackItem`, `GlyphSettings` and the other models |

## Conventions

- **Settings toggle** (5 files): field on `GlyphSettings` (default value) → key in `NothingPreferencesStore.Keys` → read in
  `glyphSettingsFlow` → `suspend fun setX` on the store → pass-through on `NothingMusicRepository` → `fun setX` on the
  ViewModel → `CleanPreferenceRow(title, subtitle, checked, onCheckedChange, tag = "switch_...")` in
  `SourcesAndGlyphScreen` → wire `onToggleX` in `NothingChordApp`. Read it back in the ViewModel with `glyphSettings.value.x`.
- **Room change**: bump `version`, add a `Migration(n, n+1)` in `NothingChordDatabase`, register it in `getInstance` **and**
  in the `room migration 3 to 4` test in `ExampleRobolectricTest` (the test opens the DB through Room, so a missing
  migration fails it).
- **Haptics/feedback**: `triggerHaptic()` / `triggerConfirmHaptic()` and `emitFeedback("...")` on the ViewModel.
- **Screens** are stateless: data and callbacks come in as parameters; state lives in the ViewModel or `remember`.
- **New UI**: Nothing aesthetic — black background, `GeistFontFamily` for reading text, `NdotFontFamily` for display
  numbers/words, red `0xFFD71921` accent, rounded containers, `graphicsLayer` for motion.
- `isMinifyEnabled = true` in release; keep rules in `app/proguard-rules.pro`.

## Reading this repo cheaply (important)

This codebase is ~31k lines of Kotlin and five files hold half of it. **Never `cat` a whole file.**

1. `rg -n "<symbol>" app/src` first; then read only the window: `sed -n '2440,2600p' <file>` or a `read_file` offset/limit.
2. In `NothingChordViewModel.kt` the sections are marked with comments (`// ---- Swipe deck ----`); jump to the marker.
3. The swipe deck lives at `NothingChordViewModel.kt` "Swipe deck" + `SwipeScreen.kt` + `SwipeModel.kt` + `PreviewApi.kt` + `PreviewPlayer.kt`.
4. Settings UI is `SourcesAndGlyphScreen.kt`; settings storage is `NothingPreferencesStore.kt`; settings type is `GlyphSettings`.
5. Do not read `app/src/main/res/font/*`, `public/assets/**` or `.aistudio/**` — binary assets, no code.
6. A patch that applies cleanly is worth more than a wide refactor: touch the lines you were asked about, keep the
   file's existing style, no reformatting, no drive-by renames.

## Gotchas

- Pushing to main does not build. Tag or dispatch if you want CI to run.
- A tag build ignores the `versionCode` in `build.gradle.kts` (the tag wins).
- The swipe deck's cards are `PreviewCard`; `SwipeModel` is a process-wide singleton persisted through `SwipeStore`.
- `PreviewApi` searches external APIs; the deck is rebuilt by `loadDeck()` whenever it drops below 8 cards.
- Never commit a keystore, `.env`, or a real API key.

## Changelog (required for every update)

- Before tagging, add a `# Nchord vX.Y.Z` section to the TOP of `RELEASE_NOTES.md`, ending with `---`. CI fails without it.
- Short plain-English bullets for the listener. It is shown in the in-app update overlay.
- For bug fixes, write one quirky line instead of listing them, e.g. "Bugs terminated.", "Pest control on the bugs",
  "We would be in utopia if it weren't for these bugs".
