# NChord

Android music player in a monochrome, one-red Nothing style, with an honest audio pipeline.

**3.0 is in development. Do not update a 2.x install you care about yet:** the 2.x library
and downloads are not migrated (the files stay on disk, but 3.0 does not read them).

## Build
CI builds a signed APK on every push to `nchord-3`. Locally: `./gradlew :app:assembleDevDebug`.
Requires Android 8.0+.

Plan: `docs/NCHORD_AURIS_UPGRADE_PLAN.md`. Design: `docs/NCHORD_DESIGN_LANGUAGE.md`.

## Credits and licence
GPL-3.0. A fork of [Auris](https://github.com/OreoMuncher45/Auris) by OreoMuncher45, which forks
[BitChord](https://github.com/kushagrasinghx/BitChord) by kushagra. Includes work from Convx,
Zenith and JamesDSP; see `NOTICE`.
