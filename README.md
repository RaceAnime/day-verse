<div align="center">
  <img src="docs/logo.png" alt="Day Verse Logo" width="128" height="128" />
  <h1>Day Verse</h1>
  <p>Unified Android mobile media hub for <strong>Anime, Movies, Series, Manga, Novels, and IPTV</strong> — powered by real extension runtimes and a <strong>Tadami Aurora</strong> dark theme.</p>
  <p>
    <a href="https://github.com/RaceAnime/day-verse/releases"><img src="https://img.shields.io/github/v/release/RaceAnime/day-verse?color=38BDF8&label=Release" alt="Latest Release" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-818CF8" alt="GPL-3.0" /></a>
  </p>
</div>

## What's inside (`v3.0.0`)

- **Real Extension Runtimes (Android mobile only, `arm64-v8a` & `armeabi-v7a`):**
  - **CloudStream / SkyStream `.cs3`** via bundled real `cloudstream3.jar`, `NiceHttp`, `Jackson`, `Jsoup`, and WebView/Cloudflare resolvers.
  - **Aniyomi v16 & Mihon `.apk`** via real `OkHttp 5.4` (brotli/zstd), `Jsoup 1.22`, `Injekt`, `kotlinx.serialization`, `androidx.preference`, and `SManga` dual-ABI bytecode bridge.
  - **JavaScript Ecosystems** (Vega, Nuvio, LNReader, Anymex/Sora) via embedded **QuickJS** (`quickjs-kt-android`).
  - **Kotatsu, Stremio, Seanime, Universal Scrapers, Auto Extensions, IPTV (M3U/M3U8), Media Servers (Jellyfin/Emby/Plex/Kavita/Komga/OPDS), Debrid (Real-Debrid/AllDebrid/Premiumize/TorBox), and TorrentServer.**
- **Dual Playback Engine:** **Media3 / ExoPlayer** (HLS/DASH/SmoothStreaming/RTSP + NextLib) **+ `libmpv`** with auto-fallback, custom headers, subtitles, audio tracks, gestures, and background **WebView stream sniffing**.
- **Full Readers & Library:** Region-decoded **Manga Reader** (Webtoon / Paged LTR / RTL / Vertical), **Novel Reader**, real background downloads, Anime calendar, AniList/MAL/Kitsu/Trakt/Simkl trackers, backup/restore, device pairing, and crash diagnostics.
- **Clean Branding:** Android mobile only (`com.raceanime.dayverse`, no TV leanback UI), Day Verse logo, **Tadami Aurora** dark palette, and zero bundled third-party pirate repositories.

## License

Licensed under **GPL-3.0** — see [`LICENSE`](LICENSE) and [`CREDITS.md`](CREDITS.md).
