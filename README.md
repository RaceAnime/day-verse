# Day Verse

Independent, unified, open-source **Kotlin Multiplatform + Compose Multiplatform** media app combining manga/comics, anime/video, light/web novels, EPUBs, multi-engine repositories, and local `.jar` parser import — targeting **Android** (`arm64-v8a`, `armeabi-v7a`, `x86_64`) and **Desktop x64 / amd64** (Windows & Linux).

> **Clean & Private by Default:** Zero telemetry, zero analytics, and zero hardcoded pirate repositories or copyrighted content bundled. Add your own repository URLs or local files inside **Extensions**.

## Architecture

- `core/` — Shared domain models (`MediaItem`, `ExtensionRepo`, `ExtensionItem`, `ContentUnit`, `DownloadTask`, `MediaServerConfig`, `DebridConfig`, `IptvPlaylist`, `ScraperRule`, `TrackerConfig`), atomic JSON storage, `*.dvbackup` backup/restore, repo-pack cloning, M3U/M3U8 IPTV parser, and Ktor multi-platform `HttpGateway` (`OkHttp` on Android, `CIO` on Desktop).
- `extensions/` — Universal extension engine:
  - `RepoFetcher` supporting `index.min.json` (Tachiyomi/Mihon/Aniyomi), `plugins.json` (LNReader), `manifest.json` (Stremio Addons), CloudStream repo JSON, and generic provider feeds.
  - `EmbeddedJsRuntime` (Mozilla Rhino in interpreted mode for Android ART + Desktop x64) with `fetch`/`storage`/`dayjs`/`urlencode` shims and universal CommonJS/ESM/default-export unwrapping (`popularNovels`, `searchNovels`, `parseNovel`, `parseChapter`).
  - `PlatformJarLoader` for Kototoro-style local `.jar` extension import (`DexClassLoader` read-only on Android 14+, isolated `URLClassLoader` on Desktop x64).
- `shared-ui/` — Material 3 Expressive + Glassmorphic Compose Multiplatform UI with 5 curated palettes (`Obsidian Midnight`, `Ocean Slate`, `Deep Violet`, `Emerald Dusk`, `Pure OLED Black`), toggleable `Glass Effects: On / Reduced / Off`, floating pill nav (phone) & glass rail (tablet/desktop), **Discover**, **Library**, **Sources & Global Search**, **Extensions Hub** (`Manage / Repos / Installed / Clone`), **Downloads/History**, flicker-free **Novel Reader**, and **Settings**.
- `app-android/` — Android entry point (`arm64-v8a`, `armeabi-v7a`, `x86_64`), Media3/ExoPlayer HLS ready, OS `.jar` intent handler.
- `app-desktop/` — Desktop x64 / amd64 entry point (Linux `.tar.gz`/`.deb`/`.AppImage`, Windows `.msi`/`.exe`).

## Supported Engines (Honest Support Matrix)

| Engine | Repo Format | Android | Desktop x64 |
| --- | --- | --- | --- |
| Tachiyomi / Mihon | `index.min.json` (APK) | Android APK | Manifest only (Android-only APK) |
| Kotatsu / Kototoro | Local `.jar` / parser repo | DEX / APK | JVM JAR (`URLClassLoader`) |
| LNReader | `plugins.json` (JS) | JS Runtime (Rhino) | JS Runtime (Rhino) |
| IReader | Repo / EPUB | Full Local | Full Local |
| Aniyomi | `index.min.json` (APK) | Android APK | Manifest only (Android-only APK) |
| CloudStream | `repo.json` (`.cs3`) | Android APK | Manifest only (Android-only APK) |
| Hikari / Nuvio / SkyStream / Vega / Zangetsu / Seanime | JSON repo | Manifest / HTTP | Manifest / HTTP |
| Stremio Addons | `manifest.json` (HTTP) | Full HTTP | Full HTTP |
| Anymex / Sora | JS module repo | JS Runtime (Rhino) | JS Runtime (Rhino) |
| Media Servers / Debrid / IPTV / Universal Scraper / Website | Direct URL / M3U / JSON | Full HTTP | Full HTTP |

## Build Instructions

```bash
# Android APK (arm64-v8a, armeabi-v7a, x86_64)
gradle :app-android:assembleDebug

# Desktop x64 / amd64 distributable
gradle :app-desktop:createDistributable

# Native installers (on matching OS)
gradle :app-desktop:packageDeb       # Linux
gradle :app-desktop:packageMsi       # Windows
```

## Adding Extension Repositories

Open **Extensions → Repos → Add Repository URL**, pick the engine type, paste any `index.min.json`, `plugins.json`, `manifest.json`, or JSON repo URL, and tap **Add & Fetch**. Use **Extensions → Clone** to export/import your full repository list across Android and Desktop, or **Import .jar** to load trusted local Kototoro-style parser JARs.

---
*Made with care by RaceAnime.*
