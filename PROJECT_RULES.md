\# PROJECT\_RULES.md — StreamFlowTV (Native Android / Kotlin)



\## 1. Core Architecture \& Stack

\- \*\*Language:\*\* Kotlin 100% (Coroutines + Flow).

\- \*\*UI:\*\* Jetpack Compose + Material 3 + TV Compose (`androidx.tv:tv-material`) for TV \& Touch Material 3 for Mobile.

\- \*\*Architecture:\*\* MVVM + Clean Architecture (Strict separation: `data`, `domain`, `player`, `ui`).

\- \*\*Database:\*\* Room Database + SQLite FTS4/FTS5 for instant search.

\- \*\*Media Engine:\*\* `androidx.media3` (Media3 ExoPlayer) + FFmpeg audio decoding support for `AC3` / `EAC3` / `DTS`. NEVER use legacy `com.google.android.exoplayer2`.

\- \*\*Networking:\*\* OkHttp + Retrofit + `kotlinx.serialization` (Lenient mode).

\- \*\*Image Loading:\*\* Coil (strict disk/memory caching + thumbnail sizing `100x100`).

\- \*\*Zero Google Play Services Dependency:\*\* NEVER require Google Play Services (no Firebase, Google Sign-In, or Play Integrity). App MUST work on AOSP / Chinese TV Boxes without GMS.



\## 2. Network \& Xtream API Guardrails

\- \*\*Dynamic Host (Remote Config):\*\* NEVER hardcode the IPTV server DNS/URL. Fetch the active server URL from an external JSON endpoint at startup and cache it locally.

\- \*\*SSL \& Cleartext:\*\* Enable `android:usesCleartextTraffic="true"` in `AndroidManifest.xml`. Configure `OkHttpClient` with a custom `TrustManager` to tolerate expired/self-signed SSL certificates common on IPTV servers and older Android 7-9 devices.

\- \*\*User-Agent:\*\* Enforce a standard, configurable `User-Agent` (default: `IPTVSmartersPro` or `VLC/3.0.18`) across both OkHttp/Retrofit and Media3 `HttpDataSource`.

\- \*\*Lenient JSON Parsing:\*\* IPTV servers return inconsistent field types (`stream\\\_id` or `category\\\_id` as Int or String, `null` or `"N/A"` ratings). DTOs must use lenient/safe parsing with fallback defaults instead of crashing.

\- \*\*Redirects \& Dynamic Stream URLs:\*\* Enable cross-protocol HTTP/HTTPS redirects for playback. Use `OkHttpDataSource.Factory` backed by our redirect/SSL-tolerant `OkHttpClient` (`followRedirects` + `followSslRedirects` enabled); if `DefaultHttpDataSource.Factory` is used instead, set `allowCrossProtocolRedirects = true`. Never store final redirected stream URLs permanently; always build stream URLs dynamically from `stream\\\_id` at playback time.



\## 3. Memory, Database \& Sync Guardrails

\- \*\*Streaming Parse Only:\*\* NEVER load massive M3U or Xtream JSON payloads into RAM as a single list. Use streaming JSON parsing (`JsonReader` / streaming deserialization) and batch-insert into Room DB.

\- \*\*Paging:\*\* Use `Paging 3` or lazy DB queries for large channel/VOD lists.

\- \*\*Atomic Sync \& Isolated User Data:\*\* Keep `Favorites` and `WatchHistory` in separate tables keyed by `stream\\\_id` (not auto-increment row IDs). Refresh playlists atomically without wiping user favorites/history if network drops mid-sync.

\- \*\*Background Discipline:\*\* Schedule background EPG/Playlist updates via `WorkManager`, and pause/defer heavy sync tasks during active video playback.



\## 4. Media3 Player \& Playback Guardrails

\- \*\*Audio Codecs:\*\* Ensure `AC3`, `EAC3`, and `DTS` audio tracks play properly (including software decoding fallback) so Chinese TVs do not play video without sound.

\- \*\*Low-Latency Live Buffer:\*\* Configure `DefaultLoadControl` for fast live zapping (start playback around `1500ms` buffer).

\- \*\*Auto-Reconnect Watchdog:\*\* Retry up to 3 times with buffer reset on `PlaybackException` or `BehindLiveWindowException` before displaying a playback error.

\- \*\*Stream Failover Toggle:\*\* Support switching live stream format between `.ts` (MPEG-TS) and `.m3u8` (HLS) from the player controls.

\- \*\*Lifecycle \& Screen Wake:\*\* Release player resources (`player.release()`) in `onStop()` unless Picture-in-Picture (PiP) is active. Keep screen awake (`FLAG\\\_KEEP\\\_SCREEN\\\_ON`) only while actively playing.



\## 5. Dual-UI \& TV UX Guardrails

\- \*\*Device Detection:\*\* Detect TV mode (`Configuration.UI\\\_MODE\\\_TYPE\\\_TELEVISION` or absence of touchscreen) at launch and route to TV UI vs Mobile UI sharing the same ViewModels.

\- \*\*TV Overscan Safe Zone:\*\* Keep minimum outer margins of `24.dp` vertical and `48.dp` horizontal on TV screens.

\- \*\*D-Pad Focus:\*\* Maintain clear focus states and explicit `FocusRequester` handling for remote navigation across categories, channels, and controls.

\- \*\*RTL/LTR Isolation:\*\* Keep video player surface and seekbars `LTR` even when app language is Arabic, and format mixed Arabic/English titles cleanly.

\- \*\*VOD \& Subtitles Readiness:\*\* Support seeking (`HTTP Range Requests`) and convert Arabic subtitle encodings (`Windows-1256` to `UTF-8`) cleanly when VOD/subtitles are added.



\## 6. Agent \& Code Quality Rules

\- Keep every Kotlin file under \*\*350 lines\*\*.

\- Keep Media3 player logic isolated inside the `:player` package/module.

\- Never truncate code with `// ...` or leave placeholders.

\- Include `REQUEST\\\_INSTALL\\\_PACKAGES` and `FileProvider` configuration in `AndroidManifest.xml` for future In-App OTA updates.


## 7. Project State Documentation

- At the end of each milestone (or when requested), update `STATE.md` (current stop point, verified build/test status, exact next action), `DECISIONS.md` (decisions, mistakes caught, edge cases), and `CHANGELOG.md` (concise chronological work log).
- Keep these docs factual to the repository state; do not mark work complete unless verified.
- `AGENTS.md` defines workflow/reviewer expectations; this file defines technical/product guardrails. Keep them aligned.
