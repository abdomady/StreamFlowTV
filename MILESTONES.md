# Milestones — StreamFlowTV

Status legend: **Completed** | **Next / Pending** | **Pending**

## Milestone 0 — Project Foundation
- **Status:** Completed
- **Scope:** Gradle/manifest foundation only. No UI screens, no video player.
- **Key deliverables:**
  - `gradle/libs.versions.toml` updated with modern versions (Compose BOM + Material3 + `androidx.tv:tv-material`, Media3 `androidx.media3` modules incl. HLS/RTSP/OkHttp datasource/UI, Room + KSP, Paging, OkHttp + logging, kotlinx-serialization-json, Coil, WorkManager). No legacy `com.google.android.exoplayer2`.
  - `app/build.gradle.kts` wired for Compose, `kotlinx.serialization`, and KSP; dependencies sourced from version catalog.
  - `AndroidManifest.xml` includes `INTERNET`, `ACCESS_NETWORK_STATE`, `REQUEST_INSTALL_PACKAGES`, `android:usesCleartextTraffic="true"`, and `FileProvider` for future OTA APK updates.
  - Base package structure created under `com.streamflow.iptv`: `data/remote`, `data/local`, `data/repository`, `domain/model`, `domain/usecase`, `player`, `ui/tv`, `ui/mobile`, `ui/theme` (placeholder READMEs where no code yet).
- **P1/P2 foundation fixes applied (post-review):**
  - Bumped `androidx.tv:tv-material` to `1.1.0` (aligned with Compose BOM `2026.02.01`).
  - Added Android TV launcher support (`LEANBACK_LAUNCHER`, leanback/touchscreen `uses-feature required=false`, app banner drawable).
  - Added KSP Room schema export args (`$projectDir/schemas`) and created `app/schemas/`.
  - Added `app/proguard-rules.pro` (kotlinx.serialization/Room/OkHttp-safe keeps).
  - Added `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose`, Retrofit, and Retrofit kotlinx-serialization converter deps.
  - Declared `supportsPictureInPicture` + `configChanges` on `MainActivity` (foundation for player lifecycle rule).
  - Excluded DB/sharedprefs/files/root from backup/data extraction rules.
  - Increased Gradle heap to `-Xmx4096m` and set Kotlin daemon heap.
- **Verification:** `.\gradlew.bat :app:assembleDebug --console=plain` passes.

## Milestone 1A — Networking + Remote Config + Lenient Xtream Auth
- **Status:** Completed
- **Scope:** Networking primitives, remote config, Xtream auth check only. No UI screens, no Room DB/sync, no video player.
- **Key deliverables:**
  - `data/remote/NetworkClientProvider.kt`: shared OkHttp client with trust-all SSL (self-signed/expired cert tolerance), relaxed hostname verification, configurable User-Agent (default `IPTVSmartersPro`), timeouts, redirects/retry, safe logging (redacts credentials), and lenient `kotlinx.serialization.Json`.
  - `domain/model/RemoteConfig.kt`: remote config model with placeholder remote-config URL constant, host normalization (trim slashes, support http/https, default http), candidate host resolution.
  - `data/remote/RemoteConfigRepository.kt`: fetch active host config from configurable remote JSON URL, local cache (`filesDir/remote_config.json`), safe fallback to cached/default on failure/placeholder.
  - `domain/model/XtreamAccountInfo.kt`: domain result/model + flexible serializers for inconsistent Xtream field types.
  - `data/remote/XtreamAuthService.kt`: calls `player_api.php?username=...&password=...`, parses mixed-type/null/N-A-like responses safely, returns typed success/failure.
  - `domain/usecase/AuthenticateXtreamUseCase.kt`: resolves config, tries candidate hosts, falls back only for network/server/invalid-response/config errors.
  - Focused unit tests: `RemoteConfigTest`, `XtreamAuthServiceParsingTest`.
- **Verification:** `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` passes.

## Milestone 1B — Xtream Data/Sync Foundation
- **Status:** Completed
- **Scope:** Data-layer foundation for live catalog sync (categories + live streams). No UI screens, no video player.
- **Key deliverables:**
  - Room schema/entities/DAOs in `data/local`: `live_categories`, `live_channels`, FTS table `live_channels_fts`, plus separate `favorites` and `watch_history` tables keyed by `stream_id` (sync never touches user tables).
  - Paging 3 `PagingSource` queries for categories/channels and FTS-backed channel search query.
  - `AppDatabase` (version 1, exported schema in `app/schemas/`) with forward-only migration setup (`MIGRATIONS` array) and downgrade-only destructive fallback.
  - Streaming Xtream catalog parsing (`XtreamCatalogService`) using `JsonReader` over response stream (no full JSON DOM/array load), lenient field normalization, and batched Room upserts.
  - `LiveCatalogSyncRepository` + `SyncLiveCatalogUseCase`: candidate-host fallback, batched upserts, stale-row deletion by seen IDs, favorites/history preserved.
  - WorkManager `LiveCatalogSyncWorker` skeleton with explicit playback-active defer signal (now `domain/service/PlaybackActivitySignal`, formerly `PlaybackStateStore`; worker input key retained).
  - Focused tests: `XtreamCatalogServiceParsingTest`, `LiveCatalogSyncRepositoryTest`.
- **Verification:** `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` passes.

## Milestone 2 — Media3 Player Core
- **Status:** Completed
- **Scope:** Isolated playback engine only (no full UI polish, no UI screens).
- **Key deliverables:**
  - Media3 ExoPlayer session/factory in `player` package with OkHttp datasource, configurable UA, and redirect-capable OkHttp client wiring.
  - Low-latency live buffer (`~1500ms`) and auto-reconnect watchdog (max 3 retries, reset/prepare; handles `BehindLiveWindowException` by seeking default live position).
  - Live format failover (`.ts` / `.m3u8`) with dynamic URL construction at play time (no persisted redirected stream URL).
  - AC3/EAC3/DTS handling policy: extension renderer mode preferred + decoder fallback enabled; explicit FFmpeg software-decoder fallback plan documented (no invented prebuilt binaries).
  - Lifecycle handling: release in `onStop()` unless PiP active; keep screen on only while actively playing; playback-active signal synced for sync worker.
- **Verification:** `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` passes.

## Milestone 3 — Dual UI (TV + Mobile)
- **Status:** Completed (locked on current Slice 1 + Slice 2 state)
- **Scope delivered:** Shared dark-cinema Compose UI + device form-factor routing, Live TV browse, Account/Login+Sync, Favorites/Recent, and Player screen wired through domain repository contracts to data/player layers. Lock review also closed player session recovery, atomic-sync, clean-architecture, TV safe-zone, and browse selection issues.
- **Key deliverables:**
  - Device form-factor detection/routing (`ui/theme/Layout.kt`, TV/mobile padding tokens) and shared ViewModels across TV/mobile.
  - Shared theme/tokens (`ui/theme/*`) and Live TV browse screen (`ui/live/*`) with categories/channels/search states, loading/error/empty/ready states, initial focus handling, and Paging 3 list.
  - Account/Login + Sync screen (`ui/account/*`) using `AuthenticateXtreamUseCase`/`SyncLiveCatalogUseCase`, with credential entry, active account/host display, sync status/report, and Loading/Error/Ready states.
  - Favorites & Recent (`ui/library/*`) backed by Room `stream_id`-keyed tables/DAOs; select/play/favorite/remove actions.
  - Player screen (`ui/player/*`) connected to existing `StreamFlowPlayerSession` (Media3) and dynamic URL build; LTR isolation for player surface/seekbar/timestamps; D-Pad/touch controls; reconnect/error feedback; PiP/lifecycle wiring.
  - App shell/navigation (`ui/shell/AppShell.kt`) and `MainActivity` wiring.
  - Focused tests: `ui/account/AccountViewModelTest`, `ui/session/SessionStoreTest`.
- **Queued post-lock refinements (not Milestone 3 blockers):** Add-Server-first flow, full Xtream fields including host:port UX, receiver/category layout refinements, landscape polish, extra media metadata surfaces, richer playback status badges, additional ViewModel/UI tests, and staged catalog staging to shorten the sync transaction while keeping it atomic.

## Milestone 4 — Hardening, Sync, and Release Readiness
- **Status:** Next / Pending
- **Scope:** Production hardening and operational polish.
- **Post-Milestone 3 slice 1 (Add-Server-first + full Xtream inputs):** Completed. Cold launch routes to Add Server when no active session exists; Playlist Name, Host (`host:port` supported), Username, and Password are collected and wired through normalized explicit-host auth/sync. Browse EMPTY/ERROR states remain gated behind a configured server. Slice verified with `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` (PASS).
- **Milestone 4 slice 2 (Library & content section separation):** Completed. Library now exposes explicit Favorites/Recently Watched sections (separate active list + counts), a dedicated selected-item details pane, and orientation-aware layout for TV/mobile. Verified with `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` (PASS).
 - **Post-M3 foundation (2026-12-16, requested; not a milestone close):** Server-profile password encrypted at rest (Android Keystore AES/GCM) in backup-excluded app-private profile store; restore semantics preserved. Added VOD/Series domain sync/read use-case entry points and extended `StreamUrlBuilder`/player source handling for VOD `/movie/...` and series `/series/...` URLs.
 - **Post-M3 targeted audit/hardening (2026-12-16, requested; not a milestone close):** Fail-closed Keystore cipher + quarantine of corrupt profile files, unified clear/keep auth semantics for restore and sign-in, accurate `deletedEpisodes` reporting, allowlisted VOD/series extensions, and focused tests. Verified with the required command. Remaining: instrumented Keystore/Room migration tests, durable profile writes, and other audit follow-ups in `STATE.md`.
  - **Milestone 4 VOD/Series integration slice (2026-12-16):** Completed requested navigation, Paging/FTS browse state, account sync sequencing, content-type-aware catalog actions, and VOD/Series playback wiring. Verified with the required test/build command; whole Milestone 4 remains open.
   - **Milestone 4 integration audit fixes (2026-12-16):** Completed and verified: structured mixed-content library keys/metadata and Room v3 migration, safe Series episode payload/catalog handling and error isolation, encoded playback credentials/host fail-closed behavior including bracketed IPv6 hosts, origin-aware player Back navigation, and explicit VOD/Series Paging empty/error/retry states.
  - **Milestone 4 Library/Browse refinement (2026-12-16):** Completed and verified: content-type/artwork/category/episode presentation in Library, Series selection-only browse behavior, direct VOD playback, reliable category and Paging retry states, and focused mixed-content/browse ViewModel tests. Required verification passed with 60 tests and 0 failures.
  - **Milestone 4 reviewer follow-up (2026-12-16):** Completed and verified: compact responsive Browse layout, scrollable access to all categories, section-safe Library selection, and explicit Series episode loading/error/retry states. Required verification passed with 61 tests and 0 failures.
  - **Milestone 4 final consistency follow-up (2026-12-16):** Completed and verified: stale category invalidation, last-good Paging refresh behavior, correct favorite toggle labeling, and selected-item cleanup after unfavorite. Required verification passed with 61 tests and 0 failures.
  - **Milestone 4 final TV/selection follow-up (2026-12-16):** Completed and verified: filter-safe catalog selection, recent-item removal cleanup, and deterministic TV Browse initial focus. Required verification passed with 61 tests and 0 failures.
  - **Milestone 4 final compact Browse follow-up (2026-12-16):** Completed and verified: bounded compact title/details layout and stale selected-card invalidation after category removal. Required verification passed with 61 tests and 0 failures.
  - **Milestone 4 playback recovery follow-up (2026-12-16):** Completed and verified: VOD/Series retry position preservation without changing live recovery behavior. Required verification passed with 61 tests and 0 failures.
  - **Milestone 4 practical VOD/Series UI flow (2026-12-16):** Completed and verified: sorted Series season selection, season-filtered episode playback actions, direct VOD playback retention, mixed-content Library loading/error/retry states, and focused tests. Required verification passed with 63 tests and 0 failures.
  - **Milestone 4 final Browse usability follow-up (2026-12-16):** Completed and verified: scrollable Series episode actions and compact-width horizontal root navigation. Required verification passed with 63 tests and 0 failures.
  - **Milestone 4 pre-release hardening (2026-12-16):** Completed and verified: durable atomic encrypted profile persistence, retained quarantine/fail-closed semantics, bracketed IPv6 edge-case validation, release configuration audit, and required unit/debug verification. Device/emulator testing remains intentionally pending.
  - **Milestone 4 reviewer follow-up (2026-12-16):** Completed and verified: fail-closed session update after profile save, cancellation-safe account operations, single-owner playback recovery errors, and last-good VOD/Series categories during transient refresh failures. Required verification passed with 64 tests and 0 failures.
  - **Milestone 4 final cancellation follow-up (2026-12-16):** Completed and verified: remote authentication now preserves coroutine cancellation across OkHttp/response parsing. Required verification passed with 64 tests and 0 failures.
 - **Planned deliverables:**
  - EPG/playlist background sync scheduling and playback-aware throttling.
  - VOD/subtitles readiness (seek/range support validation, Arabic subtitle encoding conversion where needed).
  - Error handling, telemetry-free diagnostics/log hygiene, performance/memory passes.
  - OTA update flow wiring (using existing FileProvider/permission foundation).
  - Final rule-compliance audit and test coverage expansion.
