# NChord Design Philosophy & Visual System

> A Nothing-inspired music player with Auris-level fluidity. Frosted glass, not liquid glass.

## 1. Product identity

NChord should feel like a native part of Nothing OS: tactile, quiet, precise, monochrome-first and slightly playful through typography and motion.

Auris is the functional and interaction reference, not the visual authority. Borrow the quality of its transitions, information architecture and feature depth. Do not copy its Apple Music identity, liquid-glass treatment, artwork-led colour takeover or iconography wholesale.

### Five principles

1. Signal over decoration. Every element communicates playback, navigation, quality or control.
2. Frost, not liquid. Surfaces diffuse and layer; they do not refract, bend, lens, sparkle or simulate liquid.
3. Tactile precision. Controls respond immediately, settle cleanly and preserve spatial continuity.
4. Honest audio. The UI distinguishes source quality, decoded PCM, processing and output route.
5. Coherence everywhere. Home, search, library, player, Studio, settings, widgets and notifications share one token system.

## 2. Visual language

### Colour

Use the existing NChord token source as the single authority. Do not scatter literal colours through composables.

| Token | Direction | Usage |
|---|---|---|
| NColor.Black | Near-black / true black as currently defined | Dark theme foundation |
| NColor.White | Neutral white | Primary dark-theme text and icon ink |
| NColor.Paper | Warm/neutral light surface | Light theme foundation |
| NColor.Ink | Deep neutral ink | Primary light-theme text |
| NColor.MutedDark | Low-emphasis light ink | Secondary text on dark |
| NColor.MutedLight | Low-emphasis dark ink | Secondary text on light |
| NColor.Accent | Nothing red #D71921 | Selected state, key action, progress and alert |
| Frost tint | Theme-aware neutral tint | Frosted panels only |
| Frost outline | 1 dp, low-contrast neutral | Surface separation |
| Frost noise | Very subtle, optional | Prevent sterile flatness; never visible grain texture |

Rules:
- Red is a deliberate signal, not the default fill for every button.
- Do not derive the whole interface from album art. Artwork may influence player ink or a small local accent, but app identity remains monochrome/red.
- Status colours remain semantically distinct from the brand accent.
- All text/control combinations pass contrast checks in both themes and over bright/dark artwork.

### Frosted materials

Use the existing NFrost recipe system and centralise any new variants.

- Bar material: dock, mini-player, compact top bars and floating controls. Moderate blur, neutral tint, restrained outline.
- Sheet material: sheets, menus and dialogs. Stronger opacity than bars, controlled blur and optional low-amplitude noise.
- Solid fallback: low-power mode, reduced transparency, unsupported devices, screenshots and high-motion gestures.
- Snapshot frost: freeze or reuse a captured backdrop during sheet drag/settling; never recompute full-screen live blur every frame.

Never add:
- Refraction, chromatic aberration, lens distortion or liquid edge warping.
- Bright specular streaks, glossy gradients or glass bubbles.
- Nested translucent layers that reduce legibility.
- Blur behind every list row or card.

Frost is a material treatment, not the app's entire identity. Use solid surfaces for most content.

## 3. Typography

Use the existing Inter + Doto pairing.

- Doto: display moments, large section numerals, selected hero labels and limited expressive emphasis.
- Inter: body copy, settings, metadata, lyrics, buttons, forms and dense information.
- Use tabular numerals for elapsed time, duration, bitrate, sample rate, version and storage values.
- Avoid Doto for long text or small metadata.
- Preserve dynamic font scaling; do not hard-code sizes that clip at larger accessibility settings.

Hierarchy:
1. Display / hero: large Doto, short text only.
2. Screen title: Inter semibold.
3. Section title: Inter medium/semibold.
4. Primary content: Inter regular/medium.
5. Metadata: Inter regular, muted token.
6. Technical readout: Inter with tabular numerals and aligned units.

## 4. Shape, spacing and layout

Use existing NSpace and NShape tokens as the only spacing/shape authority.

- Spacing rhythm: 4 / 8 / 12 / 16 / 24 / 32 dp.
- Art corners: compact and consistent; album artwork should read as physical media, not a floating glass tile.
- Cards: restrained radius; do not make every container a pill.
- Sheets: larger radius, clear top edge and predictable drag handle.
- Pills: reserve for compact filters, source selectors and status chips.
- Hairlines: 1 dp separators with low contrast.
- Align titles, artwork, metadata and controls to stable vertical rails.

Avoid random one-off radii, deep shadows under every component, nested cards, dense screens of identical rounded rectangles and arbitrary sibling padding.

## 5. Iconography and control grammar

- Use one coherent outline icon family with consistent stroke, optical size and corner language.
- Prefer simple custom vectors for signature transport controls only when materially clearer.
- Keep play/pause, queue, lyrics, output, shuffle, repeat, like and more actions consistent across player, notification and widgets.
- A selected tab uses a small red indicator/dot and restrained tint change; do not recolour the entire navigation bar.
- Controls have clear pressed, focused, selected, disabled and loading states.
- Never rely on colour alone to communicate state.

## 6. Motion philosophy

Motion is a system. Each interaction should feel like the same product, not unrelated animations.

### Motion token contract

Keep NMotion as the single source of timing, easing and spring behaviour. These are target ranges; tune against device profiling and existing token definitions rather than adding duplicate constants.

| Motion | Target | Behaviour |
|---|---:|---|
| Press feedback | 90–150 ms | Quick scale/tint response; no bounce |
| Small state/tint change | 140–200 ms | Smooth fade/tint, no spatial travel |
| Standard content transition | 180–260 ms | Fade + small positional movement |
| Sheet/drawer settle | 260–420 ms | Spring with controlled damping |
| Player mini/full morph | 320–480 ms | Shared geometry and artwork continuity |
| Artwork palette transition | 220–360 ms | Crossfade; no sudden hue flash |
| Lyrics line change | 180–280 ms | Subtle emphasis and position shift |
| Reduced motion | Minimal | Crossfade or immediate state change |

### Interaction rules

- Press: immediate feedback. Use the existing 0.96 press-scale only where geometry supports it. Avoid repeated scaling on nested clickable parents and children.
- Tap: state changes begin in the same interaction frame; do not delay action until entrance animation completes.
- Drag: follow the finger directly. Do not animate the dragged surface toward the pointer. On release, settle to the nearest valid state using velocity and distance.
- Dismiss: use a clear threshold and velocity; cancel cleanly if the gesture reverses.
- Shared element: artwork, title and player container retain identity between mini and full states. Use one playback state and measured bounds; never render two competing player states.
- Lists: stable keys, consistent fling/snap behaviour and no animated layout changes for every metadata update.
- Dialogs/menus: originate from the invoking control when spatial context helps; use the same enter/exit grammar.
- Loading: small, quiet progress feedback. Never animate decorative skeletons indefinitely.
- Background: pause or reduce Canvas, video, FFT and ambient effects when screen is hidden or audio is paused.

### Easing and spring rules

- Use one standard easing family for fades and small transforms.
- Use springs for physical interactions: sheet settling, drag release and player morph.
- Avoid spring overshoot on text, icons, tiny controls and precision values.
- Avoid stacking independent springs on parent and child transforms.
- Animations must be interruptible. A second tap or gesture retargets the current animation rather than waiting for it to finish.

### Smoothness is an engineering requirement

At 144 Hz, one frame is approximately 6.94 ms. At 120 Hz it is 8.33 ms. Therefore:
- Keep animation state reads in graphicsLayer lambdas where appropriate.
- Avoid reading rapidly changing animation values in broad composable scopes.
- Do not allocate objects or decode bitmaps inside draw/animation loops.
- Cache artwork palettes and waveforms with bounded lifetimes.
- Clip blur to the smallest necessary bounds.
- Freeze/snapshot backdrop during demanding gestures.
- Profile GPU overdraw, recomposition counts, frame timelines and memory; a 144 Hz selector does not prove smoothness.

## 7. Screen-level direction

### Home
Clear editorial hierarchy: quick picks, recently played and personalised shelves. Artwork remains the main visual content; cards should not all have identical containers. Shelf order/visibility should be configurable. Loading, empty and error states preserve layout and explain what is missing.

### Search
Search field docks to the keyboard with correct IME insets. Source selection is visible but compact. Deduplicate recordings and separate canonical results from alternate versions. Keep local results responsive while network search is debounced.

### Library
Folders, playlists, albums, artists, downloads and history use consistent row/card grammar. Make offline/cache state visible without clutter. Bulk selection and destructive actions must be explicit and undoable where possible.

### Now Playing
One continuous surface between mini and expanded player. Large art with controlled edge treatment; no liquid distortion. Strong title/artist hierarchy, compact metadata and precise transport controls. Lyrics, queue, output and quality are reachable without overcrowding. Quality panel explains source → decode → processing → output. Artwork-derived ink crossfades smoothly and remains contrast-safe.

### Studio / audio output
Technical, calm and information-dense without visual noise. Show actual signal path, output route, sample rate, bit depth, channels and active processing. Distinguish capability, requested mode and achieved mode. Glyph Matrix visualiser is responsive but bounded in CPU/GPU use.

### Settings
Group by intent: Playback, Audio & output, Sources, Library, Appearance, Accessibility, Privacy and Account. Search settings with concise explanations and reset/default behaviour. Do not expose unsupported switches.

## 8. Audio information design

The UI must separate:
1. Source: provider, track/rendition and original format if known.
2. Stream: actual container/codec and bitrate or segment profile.
3. Decoder: decoder name and decoded PCM format.
4. Processing: DSP, EQ, crossfeed, spatial processing, normalisation and resampling.
5. Output: Android mixer, Bluetooth, wired output or USB DAC; requested versus achieved format.
6. Fidelity status: verified lossless, lossy, converted, bit-perfect, unsupported or unknown.

Never use one ambiguous quality label for all six layers. Never call simulated spatial widening Dolby Atmos. Never infer bit depth from a filename or container.

## 9. Accessibility and reduced motion

- Respect system animator duration scale and provide an in-app reduced-motion setting.
- Reduced motion disables parallax, large shared-element travel, decorative loops and nonessential Canvas/video effects.
- Preserve focus and TalkBack semantics on every custom control.
- Touch targets follow Android accessibility guidance.
- Test dark/light themes, high contrast, large font scale and bright/dark artwork.
- Haptics are optional, subtle and never the only feedback.

## 10. Implementation guardrails

- Use existing NTokens, NMotion, NFrost and theme infrastructure; extend rather than duplicate.
- No hard-coded colour, spacing, radius, duration or spring values inside feature composables.
- Keep design-system components in shared UI packages and feature state in feature modules.
- Keep playback state out of composable-local state.
- Avoid new dependencies unless they solve a demonstrated gap and pass licence/security review.
- Preserve package ID, permanent signing key, library/downloads and Room/DataStore compatibility.
- Preserve upstream GPL-3.0 notices and third-party attributions.

## 11. Visual QA checklist

- [ ] Frost is neutral, legible and never refractive/liquid.
- [ ] Light and dark themes have equivalent hierarchy.
- [ ] Red is reserved for meaningful emphasis.
- [ ] Doto is limited to display moments; Inter handles functional text.
- [ ] All screens use shared spacing and shape tokens.
- [ ] Mini/full player transition preserves artwork and title continuity.
- [ ] Drag gestures track the finger and settle without jumps.
- [ ] Dialogs and menus share a consistent motion grammar.
- [ ] Artwork palette changes never flash or make controls illegible.
- [ ] Search keyboard docking respects IME/system insets.
- [ ] Reduced motion disables nonessential movement and ambient visuals.
- [ ] No continuous blur/Canvas/video work when hidden or idle.
- [ ] 60/90/120/144 Hz frame timelines are profiled.
- [ ] TalkBack, font scaling and contrast are checked.

## 12. References

- [Auris](https://github.com/OreoMuncher45/Auris) — feature and interaction reference.
- [Auris releases](https://github.com/OreoMuncher45/Auris/releases) — capability reference.
- [NChord](https://github.com/harshit-nimje/Nchord) — implementation baseline.
- [Implementation roadmap](./AURIS_PARITY_IMPLEMENTATION_PLAN.md) — phases and acceptance criteria.
