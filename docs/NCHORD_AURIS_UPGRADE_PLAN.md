# NChord ← Auris — implementation plan (v2)

**v2 · 31 Dec 2026.** Supersedes the first draft and merges the best of the two documents on
`docs/auris-parity-roadmap` (`AURIS_PARITY_IMPLEMENTATION_PLAN.md`, `NCHORD_DESIGN_PHILOSOPHY.md`).
Every claim below was checked against the Auris source tree, not its README.
Companion: `NCHORD_DESIGN_LANGUAGE.md` (tokens, motion grammar, component specs).

---

## 0. The call

**Fork Auris and re-skin it as NChord.** Do not port Auris features into today's NChord.

| | A. Port Auris into today's NChord | B. Fork Auris, re-skin as NChord |
|---|---|---|
| Base | the 43-file, 26k-line AI Studio app (`com.example`, `MediaPlayer`) | Auris v3.3 (`com.music.bitchord`, Media3 1.11 + precision sink + DSP) |
| Player | `MediaPlayer` has no audio-processor chain — the precision sink, EQ, spatial, Sing and Automix DSP cannot attach; the player would be replaced anyway | already wired: `PrecisionAudioSink`, `DspChain`, `OutputNegotiator`, `ExclusiveSession` |
| Effort | rewrite ~20 subsystems on a player that cannot host them; months | re-theme (tokens, theme, glass, components) + carry NChord's own pieces; weeks |
| Upstream | none | stays mergeable (`upstream` remote) |
| Verdict | rejected | **chosen** |

Auris is the body (engine, sources, features). NChord is the face (Nothing OS: monochrome, Doto,
one red, frost) and the voice (honest numbers).

---

## 1. Baselines — corrected

### 1.1 Fork from the **v3.3 tag**, not from `main`

Auris's default branch `main` is stale: its `app/build.gradle.kts` says `versionName 2.2.13`,
`versionCode 75`. The current release is **v3.3** — the tag `v3.3`, `versionName 3.0.29`,
`versionCode 134` (released 25 Nov 2026, built from branch `test/v3.4`). `v3.3` is 919 files and
233k lines ahead of `main`.

| | Auris `main` | **Auris `v3.3`** | NChord today |
|---|---|---|---|
| version | 2.2.13 / 75 | **3.0.29 / 134** | 2.2.1 / 7 |
| app | 409 kt, 135,314 lines | **648 kt, 205,960 lines** | 43 kt, 26,317 lines |
| shared (KMP) | 115 kt, 22,257 | **165 kt, 31,878** | — |
| sharedUi (CMP) | 68 kt, 23,679 | **115 kt, 41,167** | — |
| desktopApp | 168 kt, 39,688 | **181 kt, 41,347** | — |
| extra modules | — | **`:audio:decent-usb-audio-driver`**, Go `backend/`, C++ `native/` | — |
| screens | 15 | **43** | 8 |
| unit-test files | 159 | **221** | 2 |
| SDK | compile 37, min 26, target 36 | same | compile 36, min 24, target 36 |
| player | Media3 + precision sink | **+ exclusive USB / AAudio / bit-perfect mixer, JamesDSP, AudioFidelity score** | `MediaPlayer` |
| licence | GPL-3.0 | GPL-3.0 | none in repo |

**v3.3-only capabilities that the first draft missed** (all present in `v3.3`):

| Capability | File |
|---|---|
| Fidelity score 0–100 with per-stage deductions ("87 because the system mixer is in the path and the EQ is on") | `playback/audio/AudioFidelity.kt` |
| Exclusive sessions: direct USB, AAudio exclusive, Android 14 bit-perfect mixer | `playback/audio/ExclusiveSession.kt`, `BitPerfectMixer.kt`, `playback/usb/ExclusiveUsbOutput.kt`, `bitperfect/` |
| USB DAC info / monitor / UAC feature volume | `playback/usb/UsbDacInfo.kt`, `UsbDacMonitor.kt`, `UacFeatureVolume.kt` |
| JamesDSP (reverb, bass boost, width, tube warmth, limiter) | `playback/audio/JamesDspProcessor.kt`, `ui/screens/JamesDspSheet.kt` |
| Simulated Atmos — honestly named a *sound effect*, not a stream | `playback/audio/SimulatedAtmosProcessor.kt` |
| Podcasts (iTunes) and audiobooks | `data/podcast/`, `ui/screens/ItunesPodcastScreen.kt`, `AudiobooksScreen.kt` |
| Settings split into ~25 screens (Audio, BitPerfect, Appearance, Catalog, Playback, Downloads, …) | `ui/screens/Settings*.kt` |
| Sources backup / restore | `ui/screens/SourcesBackup.kt` |
| Quick Picks, Continue Listening, blocked artists, onboarding | `QuickPicksScreen.kt`, `ContinueListeningScreen.kt`, `BlockedArtistsSection.kt`, `ui/onboarding/` |

### 1.2 What the `docs/auris-parity-roadmap` baseline got wrong

That document set describes "NChord v3.0.0" — the hardened Auris fork that was pushed on 31 Dec and
**reverted the same day**. Current `main` is `2ae22df` (v2.2.1): the AI Studio app, `com.example`,
`MediaPlayer`, 43 files. So:

- its "existing" `NTokens` / `NMotion` / `NFrost` and "Inter + Doto" do not exist in the repo today
  (they came from the reverted patch; the repo's real fonts are Doto + Space Grotesk + Space Mono);
- its "existing source-registry decision" (block Tidal / Hi-Res / module kinds) was that patch's
  choice, reverted with everything else;
- its Phase 0 ("audit the current codebase") is still right in spirit — but the audit it asks for
  has been done here for Auris, and the NChord side is small enough to list in §3.

The two docs on the branch are otherwise sound and their audio-truth model and engineering
principles are adopted below. The branch itself is based on `2ae22df` and only adds the two
markdown files — merging it brings no code back.

### 1.3 What NChord has today that Auris does not (keep)

Nothing palette (`ui/theme/Color.kt`), Doto / Space Grotesk / Space Mono (`ui/theme/Type.kt`), the
frosted-glass rig (`NothingDesignComponents.kt` — `rememberGlassBackdropRig`, `FrostedGlassCapsule`),
the glyph visualiser (`DotMatrixEqualizer`, `GlyphVinylTurntable`), `NothingParticleSystem`,
`domain/WordLyrics.kt`, `domain/BeatMap.kt`, `TasteAndSearchRankingEngine`, `VibeQuery`,
`OnRepeat`, `HomeCache`, `NothingOnboardingScreen`.

---

## 2. The audio truth model — the non-negotiable contract

NChord's headline failure today is that quality is a *label*: `AudioQualityTier.LOSSLESS_LDAC`
exists while `FullStreamEngine.kt` pins YouTube's progressive AAC (itag 140/141). The fix is not a
better badge; it is to model the chain and print what each stage actually delivers.

```
Source → Stream → Decoder → PCM → Processing → Output → Hardware
```

| Layer | What it reports |
|---|---|
| **Source** | provider, track identity, rendition, container, codec, advertised quality, entitlement, availability, refusal reason |
| **Stream** | selected URL/manifest, content type, measured bitrate, fallback chain |
| **Decoder** | decoder name, input format, output PCM encoding, channels, sample rate, bit depth |
| **Processing** | EQ, spatial, Sing (vocal cut), loudness, crossfeed, resampling, bypass state |
| **Output** | AudioTrack/AudioFlinger, Bluetooth, wired, USB DAC, exclusive USB, AAudio exclusive, bit-perfect mixer — requested vs achieved format, failure reason |
| **Fidelity status** | `verified lossless` · `lossy` · `converted` · `bit-perfect` · `unsupported` · `unknown` |

Rules that go into code review:

1. Never call AAC/Opus lossless because a provider claims a high bitrate.
2. Never call simulated spatial widening "Dolby Atmos". Auris v3.3 already separates the two:
   `SimulatedAtmosProcessor` is a *sound effect*, `StreamFormat.isDolbyAtmos` (E-AC-3 JOC) is the
   stream.
3. Never infer bit depth from a filename or container — only the decoder's own numbers count.
4. A refusal says what was found and why (`SourceFormats.identify`, `SourceHealth`), never "failed".
5. One playback/session state drives player, mini player, notification, lock screen, queue and
   output panel.

**Already implemented in Auris v3.3 and inherited by the fork:** `StreamFormat`, `PrecisionAudioSink`,
`OutputNegotiator`, `DirectAudioProbe`, `LosslessOutput`, `UsbDirectManager`/`UsbDacMonitor`,
`DsdFormat`/`DsdExtractor`, `DspChain`, `EqualizerProcessor`, `SpatialAudioProcessor`,
`VocalCutDsp`, `TransitionFilterProcessor`, `CrossfadeController`, `AutomixEngineV2`,
`QualityUpgrade`, `MeasuredBitrate`, `AudioCache`, `AudioFidelity`, `ExclusiveSession`,
`SimulatedAtmosProcessor`, `JamesDspProcessor`.
**The work is to verify each on NChord's build and re-skin its UI — not to write them.**

---

## 3. Gap matrix — Auris v3.3 vs NChord today

Priority: **P0** = the point of the upgrade, **P1** = big quality jump, **P2** = later.

### 3.1 Audio (P0)

| Capability | Auris v3.3 evidence | NChord today |
|---|---|---|
| Lossless / Hi-Res / Dolby sources | addons, JioSaavn, Tidal, Hi-Res direct, YouTube/InnerTube | YouTube only, AAC/Opus itags (`FullStreamEngine.kt:1908`) |
| Stream format model | `shared/.../StreamFormat.kt` (`isLossless`, `isDolbyAtmos`) | absent |
| Precision sink + DSP chain | `playback/audio/PrecisionAudioSink.kt`, `DspChain.kt` | absent — MediaPlayer |
| Output negotiation, direct-playback probe | `OutputNegotiator.kt`, `DirectAudioProbe.kt` | absent |
| Lossless route detection (wired/USB/HDMI/LDAC/LHDC/aptX Lossless) | `LosslessOutput.kt` | absent |
| Exclusive USB / AAudio / bit-perfect mixer | `ExclusiveSession.kt`, `playback/usb/*`, `BitPerfectMixer.kt`, `:audio:decent-usb-audio-driver` | a USB-DAC boolean flag |
| USB DAC info/monitor | `UsbDacInfo.kt`, `UsbDacMonitor.kt`, `UacFeatureVolume.kt` | absent |
| DSD 64–1024 (DSF/DFF → 176.4 kHz) | `playback/dsd/*` | absent |
| Fidelity score + deductions | `AudioFidelity.kt` | absent |
| EQ, spatial, Sing vocal-cut, loudness, JamesDSP, transition DSP | `EqualizerProcessor.kt`, `SpatialAudioProcessor.kt`, `VocalCutDsp.kt`, `JamesDspProcessor.kt`, `TransitionFilterProcessor.kt` | system-equalizer intent only; Sing is a toggle |
| Automix V2 (beat-locked transitions, planner/policy) | `shared/.../AutomixEngineV2.kt`, `CrossfadeController.kt` | crossfade seconds + "automix extension" fetch |
| Track analysis (beats/vocal/mel, ONNX, native) | `TrackAnalyzer.kt`, `native/analyzer/*` | `BeatMap.kt` + lighter `TrackAnalyzer` |
| Quality upgrade (second pass, same-recording swap) | `QualityUpgrade.kt` | absent |
| Audio cache / read-ahead | `AudioCache.kt` | `HomeCache` only |
| Gapless, skip-silence, measured bitrate, BT codec tracker | `playback/smart/*`, `MeasuredBitrate.kt`, `bluetooth/BluetoothAudioTracker.kt` | speed only |

### 3.2 Sources & catalogue

| Capability | Auris v3.3 | NChord today |
|---|---|---|
| Addon protocol (`/manifest.json`, `/search`, `/stream`) | `data/sources/addon/*` | absent |
| Module index (QuickJS) | `data/sources/module/*` | absent |
| JioSaavn built-in, Tidal, Hi-Res direct | `data/sources/*` | absent |
| Source ranking, lossless preference, swap-worthiness | `SourceResolver.kt` (1,159) | absent |
| Add-by-URL detection with reasons | `SourceFormats.identify` | absent |
| Sources backup/restore | `ui/screens/SourcesBackup.kt` | absent |
| YouTube via InnerTube + PoToken | `shared/.../data/innertube/*` | own `FullStreamEngine` |

### 3.3 Library, social, extras

| Capability | Auris v3.3 | NChord today |
|---|---|---|
| Local music, SMB, WebDAV | `LocalMusicScreen.kt`, `data/smb/`, `data/webdav/` | absent |
| Podcasts (iTunes), audiobooks | `data/podcast/`, `ItunesPodcastScreen.kt`, `AudiobooksScreen.kt` | absent |
| Listen Together (party + QR + Go server) | `data/listentogether/`, `backend/` | absent |
| Discord RPC | `data/discord/` | absent |
| Flow | `data/flow/FlowEngine.kt` | absent |
| Replay | `ui/replay/*` | absent |
| Classipod (iPod theme) | `ui/classipod/*` | absent |
| Spotify Canvas, Spotify library | `data/canvas/`, `SpotifyLibraryScreen.kt` | Spotify OAuth import only |
| Lyrics providers (20 files), translation, syllable sync, offset | `shared/.../data/lyrics/*` | LRCLIB only + own `WordLyrics` |
| Scrobbling (Last.fm, ListenBrainz) | `data/scrobbling/` | **present** |
| Stats, downloads, backup | `ListeningStats.kt`, `Downloads.kt`, `data/backup/` | `InsightsScreen`, `InAppDownloadManager` |
| Cast | `playback/cast/` | absent |

### 3.4 UI, motion, system

| Capability | Auris v3.3 | NChord today |
|---|---|---|
| Folding glass nav bar, floating tab bar | `ui/components/foldingtabbar/*` (1,330-line bar) | 4-tab dock |
| Player sheet motion (spring 195, velocity handoff, glass freeze) | `ui/player/PlayerSheetMotion.kt`, `GlassMotion.kt` | own deck transitions |
| Press sheen / elastic highlight | `backdrop/catalog/utils/InteractiveHighlight.kt` | `animate*AsState` |
| Long-press morph context menu | `HeldContextMenu.kt`, `HeldMenuMorph.kt` | track sheets |
| Audio pipeline dialog, output sheet, equalizer screen | `AudioPipelineDialog.kt`, `AudioOutputSheet.kt`, `EqualizerScreen.kt` | absent |
| Settings hub (~25 screens) | `ui/screens/Settings*.kt` | one `SourcesAndGlyphScreen` |
| Widgets, cast, landscape player, nerd stats, perf monitor | `widget/`, `LandscapePlayer.kt`, `ui/performance/` | absent |
| Desktop app | `desktopApp/` | absent |
| Tests | 221 files | 2 |

---

## 4. Non-negotiable engineering principles

1. **Truthful fidelity** — source codec, decoded PCM, processing and output route are separate facts.
2. **Graceful degradation** — a refusal, unsupported decoder, missing DAC or dead addon yields a
   reason and a safe fallback; never a silent downgrade.
3. **Playback continuity** — a quality or output change never restarts playback unless it must, and
   then it says so.
4. **No main-thread work** — network, metadata, artwork decode, waveform analysis, FFT post-processing
   and cache verification stay off the UI thread.
5. **One source of truth** — one playback/session state drives every surface.
6. **Motion is functional** — transitions explain state changes; no perpetual animation or blur work
   without visible benefit.
7. **Accessibility by default** — reduced motion, contrast, 48 dp targets, TalkBack, font scaling.
8. **Incremental delivery** — every phase builds, tests and can be reviewed on its own.

---

## 5. Target shape of NChord 3.0

```
NChord/
├─ app/                 Android app (from Auris v3.3) — re-themed
│   └─ ui/theme/        NTokens.kt, Theme.kt, NFrost.kt  (new)
├─ shared/              KMP engine (untouched)
├─ sharedUi/            Compose UI (re-themed)
├─ desktopApp/          keep (shares sharedUi) — decision D4
├─ backend/             only if Listen Together ships — D5
├─ native/              analyzer + ffmpeg
├─ audio/decent-usb-audio-driver/   exclusive USB driver (v3.3)
├─ docs/                this plan + the design language
└─ LICENSE              GPL-3.0 (Auris is GPL-3.0 — a fork must stay GPL-3.0)
```

**The whole visual diff lives in four new/rewritten files:**

| File | Contents |
|---|---|
| `ui/theme/NTokens.kt` | `NColor`, `NSpace`, `NShape`, `NMotion`, `NType` — design doc §2–3 |
| `ui/theme/Theme.kt` | NChord colour schemes, typography, shapes |
| `ui/components/NFrost.kt` | two frost recipes (bar / sheet) on Haze |
| `ui/components/NPress.kt` | press scale 0.96 + sheen (ported from `InteractiveHighlight`) |

**Delete (the "no liquid glass" rule):** `LiquidGlass.kt`, `LiquidGlassHaptics.kt`, `GlassEffect.kt`,
`GlassTintTokens.kt`, `ConvxOuterDarkRim.kt`, `ui/components/backdrop/**` (Convx engine), the
refraction paths in `GlassFoldingNavBar`/`GlassNavBar`. Replace every `Modifier.liquidGlass(...)`
with `NFrost.bar/sheet` (Haze) or the NChord GraphicsLayer rig.
**Fonts:** delete `sf_pro_display_*.otf` (+ desktop copies); add `doto.ttf`, `space_grotesk.ttf`,
`space_mono.ttf` with their OFL files.

---

## 6. Phases

Each phase ends in a shippable, reviewable state: a tag, screenshots, a ticked checklist.

### Phase 0 — Fork, baseline, identity (1 day)

1. Fork from **tag `v3.3`** → `harshit-nimje/NChord`; add `upstream` remote.
2. Keep `LICENSE` (GPL-3.0), `NOTICE`, BitChord + Auris + Zenith + JamesDSP credits; add the
   NChord fork line.
3. Archive the AI Studio app first: tag `v2.2.1-ai-studio`, branch `archive/2.x`.
4. Baseline audit (from the parity doc): record commit, Gradle/JDK/SDK, flavours, signing; build
   debug + prod; run unit tests; trace one track through source → decoder → PCM → DSP → output;
   capture cold start, player-open, source-resolve, dropped frames, memory; write the evidence
   table (working / partial / broken / absent / unverified) for every row in §3.
5. Set `versionName "3.0.0"`, `versionCode 8` (D1), `applicationId` (D1).
6. Point `AppUpdateChecker.LATEST_RELEASE_URL` and `DiscordRPC.PROJECT_URL` at
   `harshit-nimje/NChord`.
7. CI: one Android workflow — `assembleProdRelease` + signed release on `v*` tags using the repo's
   existing secrets; drop the desktop/WSA/backend workflows unless kept (D4/D5).
8. README + RELEASE_NOTES rewritten.

**Exit:** signed NChord APK from CI, GPL-3.0 in the repo, credits in the README, evidence table
written.

### Phase 1 — Theme foundation (2–3 days)

1. `NTokens.kt` from the design doc; every later phase reads from it.
2. `Theme.kt`: dark = `#000000` / `#121214` / `#1C1C20`, accent `#D71921`, muted `#8E8E93`; light =
   `#F5F5F2` / `#FFFFFF` / `#0A0A0C`; shapes 6/12/20/24/28.
3. Typography: Doto (display), Space Grotesk (body/UI), Space Mono (telemetry); delete SF Pro.
4. `NFrost.kt` + `NPress.kt`; strip the Convx liquid-glass engine; `LocalLiquidGlassEnabled = false`.
5. Component pass: `FloatingBottomBar` → dock, `FrostedTopBar`, `MiniPlayer`, sheets/dialogs,
   `NowPlayingScreen` header, `SongActionsSheet`, the ~25 `Settings*` screens.
6. Screenshot parity sheet, both themes.

**Exit:** `grep -r "sf_pro_display\|liquidGlass\|#FF453A\|SFProDisplay" app/ sharedUi/` is empty;
every frosted surface is `NFrost`.

### Phase 2 — Audio truth and playback foundation (the core, 1–2 weeks)

1. Confirm Media3 1.11 + `PrecisionAudioSink` + `DspChain` build and play on NChord.
2. Pipeline inspector (`AudioPipelineDialog`) reading the six layers; the `AudioFidelity` score with
   its deductions; honest labels (`Simulated Atmos` never shown as Dolby Atmos).
3. Turn on: `StreamFormat`, `OutputNegotiator`, `DirectAudioProbe`, `LosslessOutput`, DSD,
   `ExclusiveSession` (exclusive USB / AAudio / bit-perfect mixer), `UsbDacMonitor`.
4. DSP: EQ, spatial, Sing (vocal cut), loudness, JamesDSP, transition filter.
5. `QualityUpgrade` (dual-decoder preload, offset alignment, fallback to the original stream),
   `MeasuredBitrate`, `AudioCache` read-ahead.
6. UI: `AudioOutputSheet` ("Dolby Atmos · 24-bit · 96 kHz · USB DAC"), `EqualizerScreen`,
   `SingSheet`, `JamesDspSheet` on NChord tokens.

**Exit:** a 24/96 FLAC from an addon plays bit-perfect over USB and the output sheet says so; an
E-AC-3 JOC track is labelled Atmos, a simulated widening is labelled simulated; no false lossless
claim survives the fixtures (16/24-bit conversion, resampling, BT/USB disconnect, malformed
manifest, unsupported codec).

### Phase 3 — Sources, extensions, catalogue resilience (2–4 days)

1. `SourceRegistry` / `SourceResolver` / `SourceKind`: addons (rank 0), JioSaavn (opt-in), YouTube.
2. Add-by-URL detection with refusal reasons; health checks; ordering.
3. Sources screen rebuilt on NChord tokens; `SourcesBackup` export/import (password-protected,
   conflict preview, never silently overwrite credentials).
4. Per-connection quality ceiling (`AudioQuality.permits(kind)`).
5. Tidal / Hi-Res / module index: D8.

**Exit:** add an addon by URL → search → FLAC; lossless preferred over YouTube when the ceiling
allows; a refused URL says why; a failed addon never strands the queue.

### Phase 4 — Player, motion, Nothing OS visual system (P0, can overlap Phase 1)

Implement the design language. Consolidate mini + full player into one stateful surface with shared
artwork identity and measured bounds; gesture expand/dismiss with velocity-aware spring settling;
artwork palette async + cached, contrast-safe, no stale flash; optional Canvas with lifecycle
rules; quality details as a compact pipeline card; menus anchored to their control; frost frozen
during high-velocity transitions; one insets/IME model for search, folding nav and bottom nav.

**Exit:** no mini/full visual jump; no dropped frames attributable to blur or artwork decode; all
motion respects reduced motion; surfaces legible over bright and dark artwork.

### Phase 5 — Listening intelligence and advanced playback (P1)

Audit Flow (threshold, skip/ban, diversity, refresh, persistence, no autoplay); Automix full editor
(waveform cache, beat grid, snap points, preview, vocal gating, cancellation); Sing; Replay/history
with visibility controls; AI badge only with a defensible signal (never silently block unless strict
mode); queue/radio/autoplay/recommendations/Listen Together share one playback contract.

**Exit:** repeatable queue; deterministic Automix tests; no runaway analysis memory; settings persist.

### Phase 6 — Library, downloads, offline reliability (P1)

Library folders/collections; cache/history management; Download all + playlist-follow with storage
estimates and cancellation; explicit cache states (absent / queued / downloading / partial /
verified / playable / failed); resumable partials with length/checksum verification; downloaded
file kept as offline fallback while online upgrade is attempted; real offline mode (block network,
local only, report unavailable); artwork export; podcasts/audiobooks only after the music library
is stable.

**Exit:** offline playback survives process death/reboot; partial files never look complete;
user-deleted downloads never reappear.

### Phase 7 — Search, home, Spotify, social (P1/P2)

Spotify PKCE audit (token refresh, scope minimisation, disconnect deletes tokens); library import;
canonical-recording ranking with alternates exposed; dedup; podcast search if included; Discord
RPC and scrobbling opt-in only; account/source rows with clear state and revoke.

### Phase 8 — Accessibility, diagnostics, performance (P1/P2)

In-app performance monitor with copyable, privacy-safe diagnostics; instrument startup, transitions,
source lookup, decoder init, queue build, cache I/O, frame timing, memory; profile 60/90/120/144 Hz
(144 Hz is not universally better); lazy lists, stable keys, immutable UI models, bounded caches;
warm expensive material paths off the critical path; reduced-motion and low-power presets; TalkBack
semantics, contrast, font scaling, keyboard nav.

### Phase 9 — Release hardening

Keep package id and signing key for in-place upgrades; Room/DataStore migrations with backup and
rollback tests; unit, integration, UI, source-contract, audio-fixture, accessibility and long-session
tests; ABI packaging; staged release with checksums, known limitations, migration notes, feature
verification report; keep the rollback tag and previous APK.

---

## 7. Decisions

| # | Decision | Options | Recommendation |
|---|---|---|---|
| D0 | **Which Auris** | `main` (2.2.13) vs **v3.3** | **v3.3 tag** — 919 files ahead; `main` is stale |
| D1 | **applicationId + signing key** | (a) keep `com.aistudio.nothingchord.vxqrlp` + the repo's existing keystore → 2.x users update in place; (b) new id + new key → fresh install, old app stays side by side | **(a)** — only the `applicationId` line changes (internal package stays `com.music.bitchord`); 2.x users keep their library. If the messy id is unacceptable, (b) and accept a reinstall |
| D2 | **Licence** | GPL-3.0 (required by Auris) | GPL-3.0, keep `LICENSE`, `NOTICE`, all credits (BitChord, Auris, Zenith, JamesDSP) |
| D3 | **Upstream sync** | merge regularly vs freeze | `upstream` remote; keep the re-theme diff in 4 files so merges stay trivial |
| D4 | **Desktop app** | keep / drop | keep (shares `sharedUi`, re-themes for free); drop its CI first if build time hurts |
| D5 | **Go backend** | keep / drop | keep only if Listen Together ships in 3.0 |
| D6 | **Sources in 3.0** | all vs addons + JioSaavn + YouTube | addons + JioSaavn + YouTube first; Tidal/Hi-Res behind a flag |
| D7 | **Fonts** | Inter + Doto (reverted patch) vs Doto + Space Grotesk + Space Mono (repo today) | **Doto + Space Grotesk + Space Mono** — already in the repo, OFL, nothing new to ship |
| D8 | **Module index (QuickJS)** | revive remote JS execution vs drop | **drop by default** — arbitrary downloaded JS is a threat surface; addons (HTTP JSON, no code) cover extensibility. Tidal/Hi-Res are plain HTTP APIs and may ship as optional built-in sources |
| D9 | **App name / icon** | "NChord" + dot-matrix icon | yes; keep the icon family, add a monochrome layer |

---

## 8. Budgets and risks

**Budgets (targets to measure):** 60 Hz 16.67 ms · 120 Hz 8.33 ms · 144 Hz 6.94 ms per frame; press
feedback within one frame; UI transitions 180–320 ms; springs settle without visible oscillation; no
network/I/O/bitmap decode/waveform/palette work on the main thread; no unbounded animation,
coroutine, decoder, cache or listener lifetime; blur clipped to the smallest surface and frozen
during gestures.

| Risk | Mitigation |
|---|---|
| Inaccurate lossless badge | six-layer model; fixture tests with known signals |
| Atmos varies by provider/device/licence | capability gate; label simulated spatial separately |
| USB exclusive conflicts with effects/other apps | explain the trade, ask consent, fall back gracefully |
| Addons expose malicious endpoints/credentials | permission-scoped addon contract, encrypted secrets, no remote script execution (D8) |
| Large port destabilises playback | phase work, contract tests, keep the fallback path |
| Blur hurts 120/144 Hz | static/snapshot frost, profile frame time and overdraw |
| Artwork transitions desynchronise | one player state, measured bounds, lifecycle tests |
| Migration loses library/downloads | migration fixtures, backup and upgrade tests |
| Upstream licence obligations missed | GPL-3.0, NOTICE, copyright headers, corresponding source |
| Test suite is red at the fork point (live Genius test; 67 untranslated keys in 15 locales) | release workflow build-only until fixed; fix translations over time |
| Build cost: compileSdk 37, NDK/CMake, ONNX, R8 (~12 min) | Gradle cache; PRs build `:app` only; release builds the splits once |

---

## 9. Definition of done

A feature is complete only when it has: a user-visible entry point where it belongs; real behaviour,
not a badge; loading, empty, error, unsupported and fallback states; lifecycle, reduced-motion,
privacy and accessibility support; tests and a reproducible verification note; no regression to
playback, queue, offline library, signing or upgrade compatibility; docs and screenshots matching
the shipped build.

Release checklist for 3.0:

- [ ] Signed APK from CI, updates in place (same id + key as 2.x, D1).
- [ ] GPL-3.0 `LICENSE`, `NOTICE`, BitChord + Auris + Zenith + JamesDSP credits.
- [ ] No SF Pro, no liquid glass, no Apple red (`grep` clean).
- [ ] Lossless addon stream plays; the output sheet shows the negotiated format honestly; the
      fidelity score names its deductions.
- [ ] Atmos labelled only for a real E-AC-3 JOC stream; simulated widening labelled simulated.
- [ ] Exclusive USB / AAudio / bit-perfect mixer verified on a device; DSD plays.
- [ ] EQ, spatial, Sing, JamesDSP, Automix V2 work and persist.
- [ ] Add-source-by-URL works; JioSaavn opt-in; YouTube fallback; refusal reasons shown.
- [ ] NChord's glyph visualiser, particle backdrop, word-timed lyrics, taste engine present.
- [ ] Player sheet at 120 Hz, no dropped frames; reduced motion honoured.
- [ ] Migration test from 2.2.1; rollback tag kept.

---

## 10. Deliberately not copied from Auris

| Left behind | Why |
|---|---|
| Convx liquid glass (`backdrop/**`, `LiquidGlass.kt`, `GlassEffect.kt`, `GlassTintTokens.kt`) | the brief: frost, not glass |
| SF Pro Display, Apple red `#FF453A`, Apple Music layout | licence and identity |
| `OreoMuncher45` update URL, Discord project URL, donation links | NChord's own repo |
| SF Symbols / Apple-shaped icon set | SF Symbols licence forbids redistribution in an Android APK (Auris's own `docs/APPLE_UI_PORT_PLAN.md` says so) |
| QuickJS module execution | threat surface (D8) |
