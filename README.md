<div align="center">
  <img src="docs/logo.png" alt="Day Verse Logo" width="128" height="128" />
  <h1>Day Verse</h1>
  <p>Unified, open-source <strong>Kotlin Multiplatform + Compose Multiplatform</strong> media hub for Manga, Anime, Novels, EPUBs, and multi-engine extensions — targeting <strong>Android</strong> (<code>arm64-v8a</code>, <code>armeabi-v7a</code>, <code>x86_64</code>) and <strong>Desktop x64 / amd64</strong>.</p>
  <p>
    <a href="https://github.com/RaceAnime/day-verse/releases"><img src="https://img.shields.io/github/v/release/RaceAnime/day-verse?color=22D3EE&label=Release" alt="Latest Release" /></a>
  </p>
</div>

> **Clean & Private by Default:** Zero telemetry, zero analytics, and zero hardcoded third-party/pirate repositories bundled. Add your own repository URLs, short codes, or local `.jar` files inside **Extensions**.

## Features (`v1.1.1`)

- **Real Extension Package Installer** — Downloads actual `.apk`, `.cs3`, `.jar`, `.js`, or `manifest.json` packages into app-private storage with live progress, HTML-error-page detection, and atomic saves. Items move to **Installed** only after verification on disk.
- **In-App `SourceExplorerScreen`** — Tapping an installed source opens `Popular`, `Latest`, `Search`, and `Filter` tabs in-app (never auto-launches external URLs unless you explicitly tap the browser icon).
- **Short-Code & Deep-Link Resolver** — Single input supports full URLs, CloudStream-style short codes (configurable resolver base URL in **Settings**), `cloudstreamrepo://`, `stremio://`, and automatic `github.com/.../blob/...` → `raw.githubusercontent.com/...` conversion.
- **Full Repo Debug Diagnostics** — Every Repo card shows HTTP status, raw parsed vs. saved counts, exact error message, and an expandable **View Debug Log** dialog.
- **Embedded Rhino JS Runtime & Local `.jar` Loader** — Runs LNReader JS plugins with CommonJS/ESM unwrapping, plus read-only Android 14+ safe `DexClassLoader` / Desktop `URLClassLoader` for trusted local `.jar` imports.
- **Edge-to-Edge Material 3 Glass UI** — 5 palettes (`Obsidian Midnight`, `Ocean Slate`, `Deep Violet`, `Emerald Dusk`, `Pure OLED Black`), toggleable glass effects, floating pill nav (phone) & glass rail (tablet/desktop).

## Honest Engine Parser Matrix

| Engine | Repo Format | Parser Status | Notes |
| --- | --- | --- | --- |
| **CloudStream** | `repo.json` → `pluginLists` (`.cs3`) | **Implemented & verified** | Recursively fetches nested `plugins.json` |
| **SkyStream** | `mega_repo.json` → `repos` → `pluginLists` | **Implemented & verified** | Recursively resolves nested meta-repos |
| **Tachiyomi / Mihon** | `index.min.json` (APK) | **Implemented & verified** | Resolves relative `apk` URLs |
| **Aniyomi** | `index.min.json` (APK) | **Implemented & verified** | Resolves relative `apk` URLs |
| **LNReader** | `plugins.json` (JS) | **Implemented & verified** | Runs via embedded Rhino JS runtime |
| **Stremio Addons** | `manifest.json` (HTTP) | **Implemented & verified** | Normalizes `stremio://` & queries catalogs |
| **Kotatsu / IReader / Hikari / Nuvio / Vega / Zangetsu / Anymex / Seanime** | Engine JSON | **Parser Pending** | Marked honestly in UI until implemented |

## Downloads

Grab the latest Android APK and Desktop Linux x64 archive from **[GitHub Releases](https://github.com/RaceAnime/day-verse/releases)**.

---
*Made with care by RaceAnime.*
