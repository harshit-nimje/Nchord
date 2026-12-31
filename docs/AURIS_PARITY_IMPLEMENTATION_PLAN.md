# NChord × Auris — Feature-Parity & Engineering Roadmap

> Status: proposed implementation plan  
> Reference: [Auris](https://github.com/OreoMuncher45/Auris)  
> Target: [harshit-nimje/Nchord](https://github.com/harshit-nimje/Nchord)  
> Baseline reviewed: NChord 3.0.0 documentation and Auris 3.3 release notes, 31 Dec 2026.

## 1. Product goal

Make NChord a first-class, lossless-first music player with the breadth of Auris and a distinct Nothing OS visual identity.

This is not a pixel-for-pixel reskin. Reuse compatible upstream implementation where appropriate, preserve upstream attribution and licences, and redesign interactions around NChord's principles:

- Frosted glass, never liquid-glass refraction or lens effects.
- Nothing-inspired monochrome foundation, precise red accents and Doto/Inter typography.
- Fast, predictable interactions with restrained, consistent motion.
- Honest, inspectable audio quality from source to output.
- User control over sources, playback, privacy, downloads and visual density.
- No feature ships as a marketing label without verified implementation and tests.

## 2. Baseline and audit confidence

NChord's README and v3.0.0 release notes describe an Auris-derived codebase. They document a frost-only theme, NFrost recipes, NMotion tokens, a lossless-first source strategy, Flow, Classipod, Automix V2, Sing, AI-track disclosure, artwork-aware player colours, download quality fallback, addon health checks, Spotify PKCE, scrobbling, synced lyrics and high-refresh rendering.

Public documentation is not a substitute for a current source/build audit. It does not prove that every listed feature is fully wired, stable on all devices, or enabled in the production flavour. Mark each capability as working, partial, broken, absent or unverified only after checking code paths and tests.

### NChord capabilities documented today

- Kotlin, Android and Jetpack Compose / Material 3.
- NFrost bar and sheet material recipes; frost-only surfaces.
- NTokens/NMotion for colour, spacing, shape, motion and typography.
- 144 Hz/adaptive/60 Hz display modes and graphics-layer/Canvas performance work.
- YouTube Music, opt-in JioSaavn and addons; source health reporting.
- Lossless FLAC probe, quality selection and local HTTP range relay.
- Spotify OAuth PKCE, taste profile, search ranking and recommendations.
- LRCLIB synced lyrics, Glyph Matrix FFT telemetry and Studio.
- Flow, Classipod, Automix V2, Sing, AI badge/strict mode and Replay are listed in the product README.
- Downloads, offline fallback, artwork saving and customisation controls.

### Existing source-registry decision

NChord v3.0.0 deliberately removed direct Tidal and Hi-Res sources and the JS module system, and blocks those source types in SourceRegistry. Do not silently reverse this security/product decision. Reintroduce extensibility through a reviewed, permission-scoped addon contract; do not revive arbitrary remote script execution.

## 3. Auris capability delta

The following comparison uses Auris's public README and releases, especially 3.0, 3.1 and 3.3. “Not documented” means the NChord public documentation does not establish parity; it does not prove that no code exists.

| Capability | Auris public feature set | NChord public baseline | Priority |
|---|---|---|---|
| Bit-perfect USB DAC | Android bit-perfect and exclusive USB output | Indicator documented; actual path unclear | P0 |
| Built-in DAC bit-perfect | Android 14+ support described | Not documented | P0 |
| DAC conversion / output monitor | Output controls, volume and DAC info | Not documented | P0 |
| Genuine Atmos decoding | Atmos source/decoder path on supported devices | FLAC probe documented; Atmos unclear | P0 |
| Codec/PCM fidelity readout | Decoded PCM rate, live pipeline | Nerd stats/lossless tier documented; verify semantics | P0 |
| Source/extension fallback | Ranked sources, refusal reporting, next-best source | Health and ranking documented; verify tier fallback | P0 |
| Addon backup/restore | Password-protected export/import and conflict handling | Not documented | P1 |
| Spotify catalogue/library | Library, home feed and imported listening data | PKCE bridge/import documented; catalogue parity unclear | P1 |
| Podcasts/audiobooks | Podcast feeds, episode resume, public-domain audiobooks | Not documented | P1 |
| Advanced Automix editor | Waveforms, snapping, beat matching, vocal gating | Automix V2 documented; editor parity unclear | P1 |
| Sing / karaoke | Lead-vocal reduction | Documented | Verify |
| Flow / radio | Personalised mix, skip/ban training, refresh | Documented | Verify |
| Classipod / Cover Flow | iPod Classic mode and click-wheel | Documented | Verify |
| Canvas / artwork motion | Matching Canvas, gradient treatment, lifecycle | Artwork palette documented; Canvas unclear | P1 |
| Library/cache management | Cache/history removal, download all, partial-cache recovery | Offline downloads documented; granular controls unclear | P1 |
| Uploaded tracks | Uploaded tracks playable | Not documented | P2 |
| Home/list interactions | Snapping shelves, long-list/search improvements | Core feed documented; parity unclear | P1 |
| Social integrations | Discord/Reddit rows and scrobbling | Scrobbling documented; Discord presence unclear | P2 |
| Player transitions | Shared mini/full panel, artwork continuity, drag dismissal | Gesture dismissal documented; inspect | P0 |
| Settings/customisation | Searchable categories and granular controls | Customisation hub documented; settings search unclear | P2 |
| Performance tooling | Monitor, crash context, resource reductions | High-refresh architecture documented; diagnostics unclear | P1 |

## 4. Non-negotiable engineering principles

1. Truthful fidelity: show source codec, decoded PCM, processing and output route as separate facts.
2. Graceful degradation: source refusal, unsupported decoder, unavailable DAC or failed extension must produce a reason and safe fallback.
3. Playback continuity: quality/output changes should not restart playback unless necessary and explained.
4. No main-thread work: network, metadata, artwork decode, waveform analysis, FFT post-processing and cache verification stay off the UI thread.
5. One source of truth: one playback/session state drives full player, mini-player, notification, lock screen, queue and output panel.
6. Motion is functional: transitions explain state changes; no perpetual animation or blur work without visible benefit.
7. Accessibility by default: reduced motion, contrast, touch targets, TalkBack and font scaling are release requirements.
8. Incremental delivery: every phase builds, tests and can be reviewed independently.

## 5. Implementation phases

### Phase 0 — Repository and runtime audit

Deliverables:
- Record exact main commit, Gradle/JDK/SDK versions, flavours, package IDs, signing configuration and release workflow.
- Build current debug and production variants; run unit tests, lint and instrumentation tests where available.
- Inventory screens, navigation, Compose components, tokens, playback service, source registry, addon APIs, cache/database schema and settings.
- Trace a real track through source selection, HTTP, decoder, PCM, DSP and output route.
- Capture cold-start, player-open, queue, source-resolution, dropped-frame, memory, CPU and battery baselines.
- Create an evidence-linked feature inventory: working, partial, broken, absent or unverified.

Exit criteria: reproducible baseline build; no undocumented assumption presented as verified; regression tests for playback and persisted data.

### Phase 1 — Audio truth and playback foundation (P0)

Build a unified audio-pipeline model and diagnostics surface before adding more quality badges.

Model each stage:
- Source candidate: provider, track identity, rendition, container, codec, advertised quality, entitlement, availability and refusal reason.
- Stream: selected URL/manifest, content type, network bitrate when measurable, segment format and fallback chain.
- Decoder: decoder name, input format, output PCM encoding, channel count, sample rate and bit depth.
- Processing: EQ, DSP, crossfeed, spatial processing, normalisation, resampling and bypass state.
- Output: AudioTrack/AudioFlinger or exclusive USB route, device capability, actual output format, bit-perfect eligibility and failure reason.

Required work:
- Separate advertised source quality from measured/decoded PCM and physical output quality.
- Add a pipeline inspector explaining conversions and loss of bit-perfect status.
- Add codec/decoder capability detection and explicit handling for FLAC, ALAC, AAC, Opus and supported Atmos formats.
- Implement safe source-tier negotiation and fallback. Never label AAC/Opus as lossless because a provider claims a high bitrate.
- Verify seamless quality upgrades with dual-decoder preloading, offset alignment and fallback to the original stream if alignment fails.
- Implement true bit-perfect USB output only where Android version, device, DAC and route support it. Request exclusive output only with user consent and explain conflicts with effects/crossfade.
- Add Android 14+ built-in DAC support only after device-level validation.
- Implement genuine Atmos decoding only when a compatible decoder and valid Atmos stream are available. Distinguish genuine Atmos from simulated spatial widening.
- Make output volume, DAC information, output monitoring and DSP bypass observable.
- Add fixtures for false lossless labels, malformed manifests, unsupported codecs, 16/24-bit conversions, resampling, Bluetooth and USB disconnects.

Exit criteria: pipeline report matches captured test signals; no false lossless/Atmos/bit-perfect claim; source refusal reasons visible; fallback never strands the queue.

### Phase 2 — Sources, extensions and catalogue resilience (P0/P1)

- Keep YouTube Music and opt-in JioSaavn as built-in catalogues unless product/legal review approves another source.
- Define a versioned addon interface for catalogue search, stream resolution, lyrics, quality tiers, auth and health checks.
- Require explicit installation/enablement; show publisher, permissions, endpoint, supported tiers, health and failure reason.
- Add extension ordering, enable/disable, update compatibility and safe rollback.
- Add encrypted, password-protected addon backup/restore. Preview imports, detect conflicts, support skip/replace, and never silently overwrite credentials.
- Rank sources using user preference, entitlement, format, measured quality, latency and health.
- Distinguish unavailable, refused, expired-auth, geo-restricted and malformed results.
- Do not execute arbitrary downloaded JavaScript or revive the removed module system without a separate threat model and explicit opt-in.

Exit criteria: addon failures are isolated; imports are recoverable; credentials are protected; quality claims are independently validated.

### Phase 3 — Player, motion and Nothing OS visual system (P0)

Implement the companion design system in NCHORD_DESIGN_PHILOSOPHY.md.

- Consolidate mini-player and full-player into one stateful surface with shared artwork identity and measured bounds.
- Add gesture-driven expansion/dismissal with velocity-aware spring settling and cancellation-safe state.
- Standardise sheet, drawer, dialog, menu, tab, queue, lyrics and quality-picker transitions.
- Make artwork palette extraction asynchronous and cached; derive accessible ink without flashing stale colours.
- Add optional Canvas/video artwork with strict lifecycle rules: pause when not visible, paused, backgrounded or reduced-motion is enabled.
- Rebuild quality details as a compact, centred and inspectable pipeline card.
- Anchor menus to the control that opened them when spatial context helps.
- Keep frost static or snapshot-based during high-velocity transitions; avoid continuous full-screen blur recomposition.
- Make search keyboard docking, scroll folding and bottom navigation share one insets/IME model.

Exit criteria: no mini/full-player visual jump; no dropped frames attributable to blur/artwork decode; all motion respects reduced motion; surfaces remain legible over bright and dark artwork.

### Phase 4 — Listening intelligence and advanced playback (P1)

- Audit Flow: favourites threshold, skip/ban feedback, diversity, repeat avoidance, refresh policy, persistence and no-autoplay guarantee.
- Bring Automix to a full editor: waveform cache, beat grid, snap points, entrance/exit markers, transition preview, beat-locking, vocal gating and safe cancellation.
- Verify Sing's vocal-reduction path and explain source limitations.
- Add optional Replay/history surfaces with user-controlled visibility.
- Add AI-generated track labelling only when backed by a defensible signal/source; expose uncertainty and never silently block unless strict mode is enabled.
- Add optional Canvas and visualiser controls without forcing continuous animation.
- Ensure queue, radio, autoplay, recommendations and Listen Together share a consistent playback contract.

Exit criteria: repeatable queue behaviour; deterministic Automix tests; no runaway analysis memory; settings persist.

### Phase 5 — Library, downloads and offline reliability (P1)

- Add library folders/collections and consistent add/remove actions.
- Add cache/history management, per-track removal and bulk operations.
- Add Download all and playlist-follow downloads with storage estimates and cancellation.
- Represent cache state explicitly: absent, queued, downloading, partial, verified, playable and failed.
- Make partial downloads resumable and verify checksums/length before marking complete.
- Preserve downloaded files as offline fallback while online quality upgrades are attempted.
- Add real offline mode: block network requests, resolve local assets only, and report unavailable tracks.
- Add artwork export and reliable metadata refresh.
- Add podcast/episode library and resume position only after core music library is stable.

Exit criteria: offline playback survives process death/reboot; partial files never masquerade as complete; user-deleted downloads never reappear.

### Phase 6 — Search, home, Spotify and social (P1/P2)

- Audit Spotify PKCE, token refresh, scope minimisation and disconnect/data deletion.
- Complete Spotify library import and optional catalogue/home feed only where terms and API capabilities permit.
- Preserve canonical/original-recording ranking while exposing alternate versions.
- Improve search deduplication and explain empty/error states.
- Add podcast search and robust RSS ingestion if included.
- Add Discord Rich Presence and scrobbling only as opt-in integrations; do not leak listening activity by default.
- Add account/source rows with clear connection state and revoke controls.

Exit criteria: auth secrets remain out of source control; disconnect revokes/removes local tokens; results are stable and explainable.

### Phase 7 — Accessibility, diagnostics and performance (P1/P2)

- Add an in-app performance monitor with copyable, privacy-safe diagnostics and recent crash context.
- Instrument startup, screen transitions, source lookup, decoder init, queue build, cache I/O, frame timing and memory.
- Profile 60/90/120/144 Hz devices; do not assume 144 Hz is universally beneficial.
- Use lazy lists, stable keys, immutable UI models, lifecycle-aware collection and bounded image/waveform caches.
- Warm expensive shader/material paths once, off the critical interaction path.
- Add reduced-motion and low-power presets; disable hidden Canvas/video/FFT work.
- Add TalkBack semantics, contrast checks, font scaling and keyboard navigation tests.

Exit criteria: performance budgets met on low/mid/high device matrix; no persistent background animation; diagnostics redact tokens and personal data.

### Phase 8 — Release hardening

- Keep package ID and permanent signing key unchanged for in-place upgrades.
- Migrate Room/DataStore schemas with backup/rollback tests.
- Run unit, integration, UI, source contract, audio fixture, accessibility and long-session tests.
- Validate supported ABI packaging.
- Publish staged release with checksums, known limitations, migration notes and feature verification report.
- Keep rollback tag and tested previous APK.

Exit criteria: clean production build, stable signature, upgrade test from current release, no data loss, documented evidence.

## 6. Performance and interaction budgets

These are targets to measure, not promises:
- 60 Hz: 16.67 ms/frame; 120 Hz: 8.33 ms; 144 Hz: 6.94 ms.
- Press feedback should be perceptible within one frame when possible.
- Standard UI transition target: approximately 180–320 ms; spring motion settles without visible oscillation.
- No network, file I/O, bitmap decode, waveform analysis or expensive palette extraction on the main thread.
- No unbounded animation, coroutine, decoder, cache or listener lifetime.
- Blur is clipped to the smallest surface and frozen/snapshotted during demanding gestures.

## 7. Risk register

| Risk | Mitigation |
|---|---|
| Inaccurate lossless badge | Model source, decoder, DSP and output independently; test known signals |
| Atmos varies by provider/device/licence | Capability-gate genuine decode; label simulated spatial processing separately |
| USB output conflicts with effects/other apps | Explain trade-offs, request consent, graceful fallback |
| Addons expose malicious endpoints or credentials | Permission-scoped API, encrypted secrets, no arbitrary scripts |
| Large feature port destabilises playback | Phase work, contract tests, retain fallback path |
| Blur harms 120/144 Hz smoothness | Static/snapshot frost, profile frame time and overdraw |
| Artwork transitions desynchronise | Shared player state, measured bounds, lifecycle tests |
| Migration loses library/downloads | Migration fixtures, backup and upgrade tests |
| Upstream licence obligations missed | Preserve GPL-3.0, NOTICE, copyright headers and corresponding source |

## 8. Definition of done

A feature is complete only when it has:
- A user-visible entry point where appropriate.
- Real behaviour, not just a badge.
- Loading, empty, error, unsupported and fallback states.
- Lifecycle, reduced-motion, privacy and accessibility support.
- Tests and a reproducible verification note.
- No regression to playback, queue, offline library, signing or upgrade compatibility.
- Documentation and screenshots matching the shipped build.

## 9. References

- [Auris repository](https://github.com/OreoMuncher45/Auris)
- [Auris releases](https://github.com/OreoMuncher45/Auris/releases)
- [NChord repository](https://github.com/harshit-nimje/Nchord)
- [NChord release notes](../RELEASE_NOTES.md)
- [NChord design philosophy](./NCHORD_DESIGN_PHILOSOPHY.md)

Recommended order: Phase 0 → 1 → 2 → 3 → 5 → 4 → 6 → 7 → 8. Audio truth and source resilience come before cosmetic polish; player redesign can proceed alongside audio work once its shared state contract is defined.
