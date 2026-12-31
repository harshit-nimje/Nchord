# NChord design language & philosophy (v2)

**v2 · 31 Dec 2026.** Merges this document with `NCHORD_DESIGN_PHILOSOPHY.md` from
`docs/auris-parity-roadmap`. Applies to NChord 3.0 (the Auris-based fork).
Companion: `NCHORD_AURIS_UPGRADE_PLAN.md`.

Auris is the **functional and interaction reference**. NChord is the **visual authority**:
Nothing OS — monochrome, dot-matrix, one red, frost not liquid glass, motion that is physics.

---

## 1. Identity and principles

1. **Signal over decoration.** Every element communicates playback, navigation, quality or control.
2. **Monochrome, one red.** Black, white and grey; `NothingRed #D71921` means primary action,
   selected/live state, or a destructive confirm. Never a decorative fill, never two reds on a screen.
3. **Frost, not liquid.** Surfaces diffuse and layer. They do not refract, bend, lens, sparkle or
   simulate liquid. (Auris's Convx liquid glass is not carried over.)
4. **Tactile precision.** Controls respond in the same frame, settle cleanly, keep spatial continuity.
   Presses shrink, never grow; sheets are critically damped and never bounce.
5. **Honest audio.** The UI distinguishes source quality, decoded PCM, processing and output route.
   A simulated spatial effect is never called Dolby Atmos; an AAC stream is never called lossless.
6. **Coherence everywhere.** Home, search, library, player, Studio, settings, widgets and the
   notification share one token system.
7. **Dot matrix is a voice, not a texture.** Doto is for titles, the clock and big numbers — nowhere else.

---

## 2. Colour — `NColor`

Single source: `ui/theme/NTokens.kt`. No literal colour in a feature composable.

| Token | Value | Use |
|---|---|---|
| `Black` | `#000000` | Dark background (true OLED) |
| `White` | `#FFFFFF` | Dark text; light surface |
| `Paper` | `#F5F5F2` | Light background |
| `Ink` | `#0A0A0C` | Light text |
| `Carbon` | `#121214` | Dark surface |
| `CarbonElevated` | `#1C1C20` | Dark raised surface |
| `Card` | `#151618` | Dark card |
| `BorderDark` | `#26262A` | Dark hairline |
| `BorderLight` | `#D4D4CE` | Light hairline |
| `PaperElevated` | `#E9E9E5` | Light raised surface |
| `MutedDark` | `#8E8E93` | Dark secondary text |
| `MutedLight` | `#5C5C60` | Light secondary text |
| `Accent` | `#D71921` | Nothing red — the only brand colour |
| `AccentSoft` | `#FF4D55` | Text on accent, pressed accent |
| `AccentContainerDark` | `#36080B` | Accent container, dark |
| `AccentContainerLight` | `#FFD9DB` | Accent container, light |
| `SignalGreen` | `#1ED760` | Spotify state only |

Rules

- Red is a signal, not a fill. One per screen. Status colours stay semantically separate from the accent.
- Do not derive the whole interface from album art. Artwork may tint player ink or a small local
  accent; the app identity stays monochrome + red.
- On dark, primary text `#F5F5F7`, secondary `MutedDark` at 100%. Disabled 38%.
- Contrast: body ≥ 4.5:1, large ≥ 3:1, in both themes and over bright/dark artwork.
- Dividers 1 dp in `BorderDark` / `BorderLight`.

---

## 3. Frost — `NFrost`

Two recipes, nothing else:

| Recipe | Blur | Tint (dark / light) | Grain | Rim (dark / light) |
|---|---|---|---|---|
| `NFrost.bar` — dock, mini player, top bar, floating controls | 24 dp | white 16% / white 78% | 3.6% / 2.8% | white 22% / black 11% |
| `NFrost.sheet` — sheets, menus, dialogs | 32 dp | white 20% / white 84% | 3.6% / 2.8% | white 22% / black 11% |

- Blur renders at **quarter resolution** — one GraphicsLayer + `BlurEffect`, upscaled. The NChord rig
  (`NothingDesignComponents.kt`: `rememberGlassBackdropRig`, 44 dp, `GLASS_BLUR_INV_SCALE`) is the
  reference; Haze surfaces use `HazeInputScale.Fixed(0.33f)` (`sharedUi/.../OptimizedHaze.kt`).
- **Solid fallback** for low-power mode, reduced transparency, unsupported devices, screenshots.
- **Snapshot frost**: freeze or reuse a captured backdrop during sheet drag/settling — never
  recompute full-screen live blur every frame (`GlassMotion`, 500 ms freeze window).
- Frost is a treatment, not the identity: most content sits on solid surfaces.

Never: refraction, chromatic aberration, lens distortion, edge warping, specular streaks, glossy
gradients, glass bubbles, nested translucent layers, blur behind every row or card.

---

## 4. Typography — `NType`

| Family | File | Used for | Weights |
|---|---|---|---|
| **Doto** (dot matrix) | `res/font/doto.ttf` | `displayLarge`, `headlineLarge`, screen titles, clock/timecode, big counters | variable 650–800 |
| **Space Grotesk** | `res/font/space_grotesk.ttf` | titles, body, labels, buttons, settings, lyrics | variable 320–700 |
| **Space Mono** | `res/font/space_mono.ttf` | telemetry: bitrate, kHz, bit depth, durations, versions | 400/700 |

(These three are already in the repo and OFL-licensed. Do not add Inter — it came from the reverted
patch; SF Pro is deleted.)

| Style | Size / weight / family | Tracking |
|---|---|---|
| `displayLarge` | 40 sp / 700 / Doto | 0 |
| `headlineLarge` | 28 sp / 700 / Doto | 0 |
| `headlineMedium` | 22 sp / 700 / Space Grotesk | −0.2 sp |
| `titleLarge` | 18 sp / 600 / Space Grotesk | −0.1 sp |
| `titleMedium` | 16 sp / 600 / Space Grotesk | 0 |
| `bodyLarge` | 15 sp / 400 / Space Grotesk | 0 |
| `bodyMedium` | 14 sp / 400 / Space Grotesk | 0 |
| `labelMedium` | 12 sp / 500 / Space Grotesk | 0.02 sp |
| `labelSmall` | 11 sp / 500 / Space Grotesk, ALL CAPS | 0.08 sp |
| `mono` | 12 sp / 400 / Space Mono, tabular | 0 |

Rules: Doto ≤ 24 characters, never in a paragraph, a list row or metadata. Sentence case; ALL CAPS
only for the 11 sp micro label. Tabular figures for anything that changes (timecode, bitrate, level,
storage). Respect font scaling — no fixed sizes that clip at 200%.

---

## 5. Shape, spacing, layout — `NSpace`, `NShape`

- Spacing 4 pt grid: `xs 4 · s 8 · m 12 · l 16 · xl 24 · xxl 32` dp. Screen gutter 20 dp, section gap
  24 dp, list row 64 dp (two-line 72), touch target ≥ 48 dp, dock 12 dp above the gesture bar.
- Radii: `art 12 · small 12 · card 20 · sheet 24 (top corners) · large 28 · pill = CircleShape ·
  hairline 1 dp`. Artwork is always `art`; cards/shelves `card`; sheets and dialogs `sheet`;
  anything tappable that is not a card is a pill.
- Elevation: **no shadows**. Depth = surface tone (`Black → Carbon → CarbonElevated`) → frost →
  1 dp rim. A floating element is frosted; an element inside a frosted surface is a flat tone.
- Align titles, artwork, metadata and controls to stable vertical rails. Avoid one-off radii,
  nested cards and walls of identical rounded rectangles.

---

## 6. Iconography and control grammar

- One outline family, 24 dp, 1.5 dp stroke, round caps; filled only for the selected state.
- Play/pause, queue, lyrics, output, shuffle, repeat, like, more are identical across player,
  notification and widget.
- Selected tab = accent icon + accent label + a 3 dp accent dot drawn 3 dp from the bottom edge.
  Do not recolour the whole bar.
- Every control has pressed, focused, selected, disabled and loading states; state is never
  communicated by colour alone.
- The dot-matrix glyph (`DotMatrixEqualizer`, `GlyphVinylTurntable`, `NdotCircularTimecode`) is a
  status instrument (playing, buffering, idle) in the dock and player header — never decoration.
- Launcher icon: dot-matrix mark on black, with a monochrome layer.

---

## 7. Motion — `NMotion`

### 7.1 Tokens

| Token | Value | Use |
|---|---|---|
| `press()` | `spring(dampingRatio = 1.0, stiffness = 1000)` | press scale, buttons |
| `ui()` | `spring(dampingRatio = 0.85, stiffness = 400)` | size/offset, indicators, chips |
| `sheet()` | `spring(dampingRatio = 1.0, stiffness = 195)` | player sheet, bottom sheets — critically damped |
| `nav()` | spring ζ 0.86, ωT 7.8 (`SpringEasing`) | dock selection, pill morph |
| `menu()` | `spring(dampingRatio = 0.83, stiffness = 330)` | long-press context menu |
| `fade()` | `tween(180)` | colour, tint, icon swap |
| `morph()` | `tween(260)` | content swap inside a sheet |
| `lyric` | `CubicBezierEasing(0.41, 0, 0.12, 0.99)` | lyric scroll and line focus |
| `art` | `CubicBezierEasing(0.215, 0.61, 0.355, 1)` | artwork scale dock ↔ player |
| `PRESS_SCALE` | `0.96` | every pressable |
| durations | instant 0 · micro 120 · fast 160 · base 180 · standard 220 · medium 260 · slow 380 ms | when a tween is right |

The duration steps come from the measured distribution in Auris (220 ×8, 180 ×6, 260 ×5, 200 ×4,
160 ×3). Use the nearest step; never invent a new one.

### 7.2 The five rules

1. **Springs for touch, tweens for state.** Anything that follows the finger or opens a surface is
   a spring; colour, tint, icon and content swaps are `fade()` / `morph()`.
2. **Critically damped sheets.** `sheet()` is damping 1.0 — a full-screen surface that bounces reads
   as a toy. Small things (chips, indicators) may overshoot slightly: `ui()` at 0.85.
3. **Press is a shrink plus a sheen.** Scale to `0.96` on `press()`, plus an additive radial sheen
   that follows the finger: lift 0.08, spot 0.15 (`InteractiveHighlight`, spring 0.5/300). Menus add
   a release pulse — a soft ring that fades as it spreads. Never a ripple. Never stack scale on
   nested clickable parents and children.
4. **Velocity is handed over.** A released drag continues at its own speed into the spring
   (`SHEET_VELOCITY_FRESH_MS` 80 ms). A sheet waits up to 300 ms for layout, never opens blind.
   Dismiss has a clear threshold and cancels cleanly when the gesture reverses.
5. **Freeze glass in motion.** While a glass surface moves it holds its last capture (`GlassMotion`,
   500 ms). Live refraction during a swipe is a trade that must not be made.

Also: state changes begin in the same interaction frame (never wait for an entrance animation to
finish); animations are interruptible (a second tap retargets the running one); shared elements
(artwork, title, player container) keep identity between mini and full states — one playback state,
measured bounds, never two competing player surfaces; loading is small and quiet, never an endless
decorative shimmer; Canvas/video/FFT/ambient work pauses when hidden, paused or backgrounded.

### 7.3 Translating Auris's smoothness into NChord

| Auris behaviour | Source | NChord token |
|---|---|---|
| Player sheet spring | `PlayerSheetMotion.kt` — `SLIDE_STIFFNESS = 195f`, critically damped, settled 0.5 px | `NMotion.sheet()` |
| Velocity handoff | `SHEET_VELOCITY_FRESH_MS = 80f` | keep |
| Layout wait | `LAYOUT_WAIT_MS = 300L` | keep |
| Window enter restored after | `WINDOW_ENTER_MS = 600L` | keep |
| Glass freeze | `GlassMotion.kt` — 500 ms window | `NFrost` freeze |
| Press sheen | `InteractiveHighlight` — spring 0.5/300, sheen 0.08, spot 0.15, release pulse | `NPress` |
| Tab press scale | `FloatingBottomBar` — 0.72 / 320 | `PRESS_SCALE 0.96` + `NMotion.press()` (NChord shrinks) |
| Tab indicator | `FloatingTabBarMotion` — `SpringEasing(ζ 0.86, ωT 7.8)`, elastic stretch | `NMotion.nav()` |
| Long-press menu | `HeldContextMenu` — 0.83 / 330 | `NMotion.menu()` |
| Lyric easing | `PlayerLyrics.kt` — `CubicBezierEasing(0.41, 0, 0.12, 0.99)` | `NMotion.lyric` |
| Artwork scale | `NowPlayingScreen.kt` — `CubicBezierEasing(0.215, 0.61, 0.355, 1)` | `NMotion.art` |
| Tween durations | 160–260 ms (180/220 most common) | `fade()` 180, `morph()` 260 |
| Haze sampling | `OptimizedHaze.kt` — `HazeInputScale.Fixed(0.33f)` | `NFrost` quarter-res |
| NChord frosted rig | `NothingDesignComponents.kt` — 44 dp, quarter-res, scroll invalidation | `NFrost` implementation |

### 7.4 Reduced motion

System animator duration scale and an in-app "reduce animation" setting both mean: durations 0,
springs snap, sheen off, blur off (flat 90% scrim), parallax off, particle system off, Canvas/video
off. Haptics stay.

---

## 8. Audio information design

The UI never uses one quality label for the whole chain. Six layers, each stated separately:

1. **Source** — provider, track/rendition, original format if known, refusal reason.
2. **Stream** — container/codec, bitrate or segment profile.
3. **Decoder** — decoder name, decoded PCM format, channels, sample rate, bit depth.
4. **Processing** — EQ, spatial, Sing, loudness, crossfeed, resampling, bypass state.
5. **Output** — mixer, Bluetooth, wired, USB DAC, exclusive USB, AAudio, bit-perfect mixer;
   requested vs achieved format; failure reason.
6. **Fidelity status** — `verified lossless` · `lossy` · `converted` · `bit-perfect` · `unsupported`
   · `unknown`.

Auris v3.3 already ships this as `AudioFidelity` — a 0–100 score with every deduction named
("87 because the system mixer is in the path and the EQ is on"). NChord shows that score and its
deductions verbatim; it does not add a friendlier badge on top.

Never: call simulated spatial widening "Dolby Atmos" (`SimulatedAtmosProcessor` is a sound effect;
`StreamFormat.isDolbyAtmos` is an E-AC-3 JOC stream); infer bit depth from a filename or container;
claim "bit-perfect" while software volume or a DSP stage is in the path.

---

## 9. Screen-level direction

| Screen | Direction |
|---|---|
| **Home** | Clear editorial hierarchy: quick picks, continue listening, recently played, personalised shelves. Artwork is the content; cards are not all the same container. Shelf order/visibility configurable. Loading, empty and error states keep the layout and say what is missing. |
| **Search** | Field docks to the keyboard with correct IME insets. Source selection visible but compact. Deduplicate recordings; canonical results separated from alternates. Local results stay responsive while network search is debounced. |
| **Library** | Folders, playlists, albums, artists, downloads, history share one row/card grammar. Offline/cache state visible without clutter. Bulk selection and destructive actions explicit and undoable where possible. |
| **Now Playing** | One continuous surface between mini and expanded. Large art, no liquid distortion. Strong title/artist hierarchy, compact metadata, precise transport. Lyrics, queue, output and quality reachable without crowding. Quality panel shows source → decode → processing → output. Artwork-derived ink crossfades, contrast-safe, no hue flash. |
| **Studio / audio output** | Technical, calm, information-dense. Show the actual signal path, route, sample rate, bit depth, channels, active processing. Capability vs requested vs achieved. Glyph visualiser responsive but bounded. |
| **Settings** | Grouped by intent: Playback, Audio & output, Sources, Library, Appearance, Accessibility, Privacy, Account. Searchable, with concise explanations and reset-to-default. Never expose an unsupported switch. |

---

## 10. Component specs

| Component | Anatomy | Motion |
|---|---|---|
| **Dock** (`FloatingBottomBar`) | capsule, 4 tabs (Home · Search · Library · Sources), icon 24 + 11 sp label; selected = accent icon + label + 3 dp accent dot; 64 dp tall, 12 dp above the gesture bar | press 0.96; dot cross-fades 180 ms; indicator slides on `nav()` |
| **Top bar** (`FrostedTopBar`) | 56 dp; Doto title when it is a screen title; back 24; actions right; frost appears when content scrolls under | fade 180 ms; large title collapses on `ui()` |
| **Mini player** | 64 dp, art 12 radius, 8 dp inset, frost bar; art 44; title 15/600, artist 12 muted; play + next; 2 dp progress on the bottom edge | swipe up → sheet on `sheet()`; art on `art` easing |
| **Player sheet** | grabber, full-bleed blurred artwork behind, title/artist, lyrics window, scrubber, transport, queue | `NMotion.sheet()`; artwork morphs from the mini player's rect; glass frozen while moving |
| **Scrubber** (`ThinSlider`) | 3 dp track, 12 dp thumb → 20 dp on drag, timecode Space Mono 12 | thumb `ui()`; seek has no easing |
| **Lyrics** | current line 22/700 white, neighbours 16/500 at 40%→25%, word-level highlight inside the line | scroll `lyric`; focus fade 180 ms |
| **Sheets / dialogs** | top radius 24, 20 dp gutter, title 18/600, actions pill; scrim 40% black | `sheet()` in, `fade()` out |
| **Buttons** | primary: accent fill, white text, pill, 48 dp; tonal: `CarbonElevated`; ghost: text only | 0.96 press + sheen |
| **List row** (`NothingTrackRow`) | 64 dp: art 44, title 15, artist 12 muted, trailing 12 mono or icon | press tint 180 ms; no scale |
| **Card / shelf** | radius 20, 1:1 art, title 15/600 below, no shadow | press 0.96 + sheen |
| **Chip** | pill 32 dp, 12/500, 1 dp border | selection `ui()` |
| **Feedback pill** | 44 dp above the dock, `CarbonElevated`, 12/500, auto-dismiss 1.8 s | fade 180, slide 12 dp |
| **Skeleton** | flat blocks at 8% white, radius 12 | static — no shimmer |
| **Equalizer** | 10 bands, 4 dp rails, 12 dp knobs, preset chips, balance slider | knob `ui()` |
| **Audio output sheet** | negotiated format in Space Mono: `Dolby Atmos · 24-bit · 96 kHz · USB DAC`; route list; fidelity score + deductions | `sheet()` |
| **Pipeline dialog** | source → decoder → DSP → sink, each row with its fallback reason | expand `ui()` |
| **Empty state** | dot-matrix glyph 48 dp, one sentence, one action | none |
| **Widget** | 2×2 / 4×1 / 4×2: art, title, transport; black ground, white type, red play | system-driven |

---

## 11. Accessibility

- 48 dp targets; contrast per §2; both themes and over artwork.
- Font scaling to 200%: Doto strings short enough to scale; body wraps.
- TalkBack semantics and focus order on every custom control; icon-only controls have descriptions.
- Reduced motion per §7.4; also respect the system animator duration scale.
- Haptics optional, subtle, never the only feedback.
- Test: dark/light, high contrast, large font scale, bright and dark artwork.

---

## 12. Performance and the 144 Hz budget

- 60 Hz 16.67 ms · 120 Hz 8.33 ms · 144 Hz 6.94 ms per frame.
- Animation state reads live in `graphicsLayer` lambdas; no rapidly changing value read in a broad
  composable scope; no allocation or bitmap decode in draw/animation loops.
- Artwork palettes and waveforms cached with bounded lifetimes.
- Blur clipped to the smallest bounds and frozen during demanding gestures.
- Profile GPU overdraw, recomposition counts, frame timelines and memory — a 144 Hz selector does
  not prove smoothness; 144 Hz is not universally better.
- No unbounded animation, coroutine, decoder, cache or listener lifetime.

---

## 13. Implementation guardrails

- Use `NTokens`, `NMotion`, `NFrost`, `NPress`, `NType` — extend, never duplicate.
- No hard-coded colour, spacing, radius, duration or spring inside a feature composable.
- Design-system components in shared UI packages; feature state in feature modules; playback state
  out of composable-local state.
- No new dependency unless it solves a demonstrated gap and passes licence/security review.
- Preserve package id, permanent signing key, library, downloads and Room/DataStore compatibility.
- Preserve upstream GPL-3.0 notices and third-party attributions (BitChord, Auris, Zenith, JamesDSP).

---

## 14. Visual QA checklist

- [ ] Frost is neutral, legible, never refractive or liquid.
- [ ] Light and dark have equivalent hierarchy.
- [ ] Red appears only for meaningful emphasis; one per screen.
- [ ] Doto only in display moments; Space Grotesk everywhere functional; Space Mono for numbers.
- [ ] Every screen uses the shared spacing and shape tokens.
- [ ] Mini ↔ full player preserves artwork and title continuity; no jump.
- [ ] Drag tracks the finger; release settles without a jump; a reversed gesture cancels cleanly.
- [ ] Dialogs and menus share one motion grammar.
- [ ] Artwork palette changes never flash and never make controls illegible.
- [ ] Search keyboard docking respects IME/system insets.
- [ ] Reduced motion removes movement, blur, particles, Canvas.
- [ ] No continuous blur/Canvas/video work when hidden or idle.
- [ ] 60/90/120/144 Hz frame timelines profiled.
- [ ] TalkBack, font scaling, contrast checked.
- [ ] Quality panel states the six layers; no label the decoder did not deliver.

---

## 15. Do / Don't

| Do | Don't |
|---|---|
| One red per screen | red fills, gradients, two accents |
| Doto for titles and numbers | Doto in body copy, rows, metadata |
| Frost for floating surfaces | frost inside frost; refraction; specular sweeps |
| Springs on touch, tweens on state | bounce on a full-screen sheet; blocking animations |
| 1 dp rims and tone steps | drop shadows |
| Honest format strings from the decoder | a "Hi-Res" badge the decoder did not negotiate |
| The 4/8/12/16/24/32 grid | one-off paddings |

---

## 16. Where each token lives

| Token | File |
|---|---|
| `NColor`, `NSpace`, `NShape`, `NMotion`, `NType` | `ui/theme/NTokens.kt` (new) |
| Material schemes, typography, shapes | `ui/theme/Theme.kt` (rewritten) |
| Frost recipes | `ui/components/NFrost.kt` (new) |
| Press scale + sheen | `ui/components/NPress.kt` (new) |
| Frosted rig (reference) | `ui/components/NothingDesignComponents.kt` — `rememberGlassBackdropRig`, `FrostedGlassCapsule` |
| Glyph instruments | `ui/components/NothingDesignComponents.kt` — `DotMatrixEqualizer`, `GlyphVinylTurntable`, `NdotCircularTimecode` |
| Particle backdrop | `ui/components/NothingParticleSystem.kt` |
| Player sheet motion | `ui/player/PlayerSheetMotion.kt` |
| Dock · top bar · mini player | `ui/components/FloatingBottomBar.kt` · `FrostedTopBar.kt` · `MiniPlayer.kt` |
| Lyrics · Now Playing · output sheet | `sharedUi/.../ui/player/PlayerLyrics.kt` · `NowPlayingScreen.kt` · `AudioOutputSheet.kt` |
| Fidelity score | `playback/audio/AudioFidelity.kt` |
| Equalizer · pipeline dialog | `ui/screens/EqualizerScreen.kt` · `ui/components/AudioPipelineDialog.kt` |
| Fonts | `app/src/main/res/font/{doto,space_grotesk,space_mono}.ttf` |
