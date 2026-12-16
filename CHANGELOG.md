# CHANGELOG.md — StreamFlowTV

This log is concise and factual. For current status/next action, see `STATE.md`.

## 2026-12-14 — Milestone 0 (Project Foundation)
- Read `PROJECT_RULES.md` and audited existing Gradle/manifest/template files.
- Updated `gradle/libs.versions.toml` with modern foundation dependencies (Compose BOM + Material3 + TV Material, Media3 androidx modules, Room/KSP/Paging, OkHttp, kotlinx-serialization, Coil, WorkManager).
- Updated `app/build.gradle.kts` to enable `kotlinx.serialization` + KSP and wire catalog dependencies.
- Updated `app/src/main/AndroidManifest.xml` for `INTERNET`, `ACCESS_NETWORK_STATE`, `REQUEST_INSTALL_PACKAGES`, `usesCleartextTraffic=true`, and `FileProvider` setup.
- Added `app/src/main/res/xml/file_paths.xml` for OTA APK staging paths.
- Created base package structure under `com.streamflow.iptv` (`data/remote`, `data/local`, `data/repository`, `domain/model`, `domain/usecase`, `player`, `ui/tv`, `ui/mobile`, `ui/theme`) with placeholder READMEs.
- Fixed AGP built-in Kotlin + KSP source-set build blocker by setting `android.disallowKotlinSourceSets=false` in `gradle.properties`.
- Verified: `.\gradlew.bat :app:assembleDebug --console=plain` passed.

## 2026-12-14 — Milestone 0 P1/P2 foundation fixes (post-review)
- Bumped `androidx.tv:tv-material` to `1.1.0` (kept Compose BOM `2026.02.01`).
- Added TV launcher support in manifest (`LEANBACK_LAUNCHER`, leanback/touchscreen features `required=false`) and app banner (`res/drawable/tv_banner.xml`).
- Added Room schema export KSP args in `app/build.gradle.kts` and created `app/schemas/`.
- Added missing `app/proguard-rules.pro` with baseline keeps.
- Added lifecycle compose (`runtime-compose`, `viewmodel-compose`) and Retrofit + kotlinx-serialization converter dependencies.
- Added `supportsPictureInPicture` + `configChanges` on `MainActivity` (foundation only).
- Hardened backup rules (`backup_rules.xml`, `data_extraction_rules.xml`) to exclude DB/sharedprefs/files/root.
- Increased Gradle JVM heap to `4096m` and set Kotlin daemon heap.
- Verified: `.\gradlew.bat :app:assembleDebug --console=plain` passed.

## 2026-12-14 — Milestone 1A (Networking + Remote Config + Lenient Xtream Auth)
- Implemented `NetworkClientProvider` (trust-all SSL for IPTV cert compatibility, configurable UA default `IPTVSmartersPro`, timeouts/redirects/retry, safe credential-redacting logging, lenient JSON config).
- Implemented `RemoteConfig` model + `RemoteConfigRepository` (remote JSON fetch with placeholder URL constant, local cache, safe fallback, host normalization).
- Implemented Xtream auth models/service/use case (`player_api.php` auth check, lenient mixed-type parsing, typed authenticated/failure result, candidate-host fallback).
- Added focused unit tests for host normalization and lenient Xtream auth response parsing.
- Found and fixed normalization edge case (`bad://` accepted; backup dedupe retained active host) and reran tests.
- Verified: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` passed.

## 2026-12-14 — Documentation standardization (requested)
- Standardized root docs to canonical names: `AGENTS.md`, `ARCHITECTURE.md`, `MILESTONES.md`, `STATE.md`, `DECISIONS.md`, `CHANGELOG.md`.
- Added `AGENTS.md` (agent workflow/scope/hygiene/build-test commands + reviewer expectations + doc update rules).
- Added `ARCHITECTURE.md` based on current implemented code/contracts (remote config + Xtream auth flow).
- Transferred decisions/changelog content from `DECISIONS_AND_LESSONS.md` / `CHANGELOG_WORKLOG.md` into `DECISIONS.md` / `CHANGELOG.md`, then removed the old duplicate files.
- Aligned `PROJECT_RULES.md` documentation rule to reference the standardized filenames.
- Verification rerun after docs standardization: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` (PASS).

## 2026-12-15 — Milestone 1B (Room DB + Streaming Xtream Sync + Paging/FTS + WorkManager skeleton)
- Added Room local schema in `data/local`: `LiveCategoryEntity`, `LiveChannelEntity`, FTS4 `LiveChannelFtsEntity`, separate `FavoriteChannelEntity` and `WatchHistoryEntity` (both keyed by `stream_id`).
- Added DAOs with Paging 3 `PagingSource` queries (categories/channels/search/favorites/history) and Flow observers; FTS-backed channel search query.
- Added `AppDatabase` (v1, `exportSchema=true`, forward-only `MIGRATIONS` array, downgrade-only destructive fallback). Room schema exported to `app/schemas/com.streamflow.iptv.data.local.AppDatabase/1.json`.
- Implemented streaming Xtream catalog sync (`XtreamCatalogService`) using `JsonReader` item-by-item parsing (no full payload in memory), lenient field normalization, and batched Room upserts.
- Implemented `LiveCatalogSyncRepository` + `SyncLiveCatalogUseCase` (candidate-host fallback, batch upserts, stale ID deletion only after successful scans; favorites/watch history untouched).
- Added `PlaybackStateStore` and `LiveCatalogSyncWorker` skeleton that defers heavy sync when playback is active/missing credentials.
- Added focused tests: `XtreamCatalogServiceParsingTest`, `LiveCatalogSyncRepositoryTest`.
- Verified KSP/AGP note: with Room present, forcing `-Pandroid.disallowKotlinSourceSets=true` fails under AGP built-in Kotlin; `android.disallowKotlinSourceSets=false` remains required for this setup.
- Verified: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` (PASS).

## 2026-12-15 — Milestone 2 (Media3 Player Core)
- Added `player` package core (no UI): `PlayerContextProvider`, `StreamPlaybackModels`/`StreamUrlBuilder` (dynamic `.ts`/`.m3u8` URL build), `PlayerFactory` (Media3 ExoPlayer, low-latency `DefaultLoadControl` ~1500ms target, no tunneling/offload tweaks for compatibility), `PlayerMediaSourceFactory` (OkHttp datasource with per-source UA + redirect-following client, HLS/TS media sources).
- Added `PlaybackRecoveryManager` (max 3 retries in window, `BehindLiveWindowException` detection -> seek default live position/reprepare, format failover between TS/HLS on recoverable playback errors) and `StreamFlowPlayerSession` (bind window wake-lock only while playing, PiP-aware `onStop` release, playback-active signal updates).
- Added `PlayerAudioCodecPolicy` documenting AC3/EAC3/DTS handling: prefer extension/available decoders and enable decoder fallback; FFmpeg software decode requires building Media3 `decoder-ffmpeg` extension matching Media3 version (no prebuilt binaries bundled).
- Added focused unit tests: `StreamPlaybackModelsTest` (URL build/format toggle/validation) and codec-policy check.
- Verified: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` (PASS).

## 2026-12-15 — Milestone 3 (Dual UI: TV + Mobile) — locked
- Delivered shared dark-cinema Compose UI with TV/mobile form-factor routing, Live TV browse (categories/channels/FTS search/Paging 3), Account login + sync, Favorites/Recent, and Media3 player screen wired to `StreamFlowPlayerSession`.
- Added `ui/shell/AppShell.kt` navigation and `MainActivity` lifecycle/PiP/window-binding wiring; player surface/seekbar/timestamps are LTR-isolated and TV overlays use 48dp/24dp safe zones.
- Lock-review fixes: session recreation after background/return; domain repository interfaces + Room implementations removed direct data/Room access from ViewModels; catalog sync wrapped in one Room transaction; category-scoped FTS and explicit browse selection; TV player safe-zone padding.
- `PlaybackStateStore` moved to `domain/service/PlaybackActivitySignal.kt`; `AccountViewModel.Factory` now receives domain use cases instead of constructing data services.
- Focused tests retained: `AccountViewModelTest`, `SessionStoreTest`; no new placeholder/stub code added.
- Review used `github-copilot/auto#intelligence` after the default free reviewer hit the OpenRouter daily limit; final review reported no lock blocker.
- Verified after all code fixes: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` (PASS, `BUILD SUCCESSFUL in 31s`); final documentation-only rerun also passed (`BUILD SUCCESSFUL in 1s`, all tasks up-to-date).
- No git commit created; workspace is not a git repository.

## 2026-12-15 — Post-Milestone 3 slice 1 (Add-Server-first + full Xtream inputs)
- `AppShell` now starts on the Add Server screen when there is no authenticated session; Browse EMPTY/ERROR states are gated behind a configured server, and Back cannot escape setup into an unconfigured Browse screen.
- `AccountPanel` collects Playlist Name, Host, Username, and Password with a scrollable TV-safe panel and explicit host-format helper text.
- `AccountViewModel` normalizes the host through `RemoteConfig.normalizeHostUrl`, passes the explicit host to auth/sync use cases, and stores the playlist name in `AccountSession`.
- `AuthenticateXtreamUseCase` and `SyncLiveCatalogUseCase` accept an optional explicit host while retaining remote-config candidate flow for existing callers.
- Added tests for `host:port` normalization/wiring, invalid-host short-circuiting, playlist-name session storage, and existing auth-failure/session behavior; updated `SessionStoreTest` and `RemoteConfigTest`.
- Verified: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` (PASS, `BUILD SUCCESSFUL in 36s`).
- No git commit created; workspace is not a git repository.

## 2026-12-15 — Milestone 4 slice 2 (Library & content section separation)
- Separated Library into explicit **Favorites** and **Recently Watched** sections with counts and a single active section list so favorites/recent items are not mixed.
- Added a dedicated selected-item details pane with play/favorite/recent actions and section-membership text; kept TV/mobile focusable controls and >=48dp targets.
- Made Library layout orientation-aware: landscape uses side-by-side list/details panes; portrait stacks section list then details.
- `LibraryViewModel`/`LibraryUiState` now expose explicit section selection and visible-items derivation; `ui/**` remains free of `data.*`/Room imports.
- Added focused unit test `LibraryViewModelTest` for default section, section switching without mixing, and repository delegation.
- Verified: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` (PASS, `BUILD SUCCESSFUL in 28s`).
- No git commit created; workspace is not a git repository.

## 2026-12-16 — VOD and Series navigation, sync, library, and playback

- Added Live/VOD/Series navigation, Paging/FTS browse state, category/search controls, and Series episode selection.
- Wired account sync through live, VOD, and Series catalogs and content-type-aware VOD/Series favorites/history.
- Wired `/movie` and `/series` playback through the existing Media3 session without changing live recovery.
- Verified: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` passed (54 tests, 0 failures).
- No git commit created.

## 2026-12-16 - Post-M3 foundation (server-profile hardening + VOD/Series domain/playback)
- Hardened server-profile credential storage at rest: added ProfileCredentialCipher + Android Keystore AES/GCM implementation (data/security/AndroidKeystoreCredentialCipher) and wired FileServerProfileRepository to encrypt password before saving and decrypt on load (backup-excluded app-private filesDir/server_profile.json retained; no credential logging). Added tests for encrypted round-trip, undecryptable payload -> null, and legacy plaintext compatibility.
- Preserved restore semantics: AccountViewModel still clears saved profile/session only for invalid/expired/disabled/config-missing auth failures; transient network/server failures keep saved profile.
- Added VOD/Series domain entry points (no UI/wiring): SyncVodCatalogUseCase, SyncSeriesCatalogUseCase, ObserveVodCategoriesUseCase/PageVodItemsUseCase, ObserveSeriesCategoriesUseCase/PageSeriesItemsUseCase/ObserveSeriesEpisodesUseCase. Sync use cases keep explicit-host and remote-config candidate fallback behavior.
- Extended playback URL support: StreamUrlBuilder now builds VOD (/movie/{user}/{pass}/{id}.{ext}) and series episode (/series/{user}/{pass}/{episodeId}.{ext}) URLs with container_extension fallback to mp4; live .ts/.m3u8 URL build and recovery remain intact. PlayerMediaSourceFactory/StreamFlowPlayerSession/PlaybackRecoveryManager updated to treat VOD/series as non-live (no live-window/format toggle fallback).
- Tests/verification: added/updated FileServerProfileRepositoryTest, StreamPlaybackModelsTest, SyncVodSeriesCatalogUseCaseTest (existing VOD/Series parsing/sync/migration tests retained). Verified with .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain (PASS, BUILD SUCCESSFUL in 46s).
- No VOD/Series UI screens, no visual redesign, no git commit.

## 2026-12-16 — Targeted audit + hardening (profile / Room v2 / VOD-Series / playback)
- Audited profile persistence, Keystore cipher, AccountViewModel restore/sign-in, VOD/Series sync use cases and repositories, and playback URL/recovery paths against `AGENTS.md` / `PROJECT_RULES.md`.
- Profile: nullable fail-closed `encrypt`, `runCatching` around all Keystore ops with no secret logging, quarantine of unreadable/undecryptable files to `server_profile.json.corrupt`, cancellation-safe load, and no plaintext written when encryption is unavailable.
- Auth: shared clear/keep predicate so transient sign-in failures no longer wipe a valid saved profile/session.
- Series sync: accurate `deletedEpisodes` count (stale per-series rows + cascaded rows from stale series), new `SeriesEpisodeDao.countForSeries()`, and a directly unit-testable stale-deletion helper.
- Playback: allowlisted/sanitized `container_extension` with `mp4` fallback; live `.ts`/`.m3u8` behavior unchanged.
- Tests: added corrupt-profile quarantine/recovery, fail-closed save, transient sign-in failure, extension allowlist, and stale-episode count coverage; harness now computes rather than hardcodes `episodesDeleted`.
- Verified: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` (PASS, `BUILD SUCCESSFUL in 1m 9s`; 45 actionable tasks: 10 executed, 35 up-to-date). Hygiene: 104 Kotlin files, none >= 350 lines; no `data.*`/Room imports under `ui/**`.
- No VOD/Series UI, no visual redesign, no git commit; workspace is not a git repo.

## 2026-12-16 — VOD/Series integration audit fixes

- Reworked Library persistence and UI models around `(content_type, item_kind, stream_id)` with metadata-backed VOD/Series/episode favorites and history; added Room v2→v3 migration.
- Hardened Series episode sync against malformed payload deletion, added per-series timeout/error accounting, and exposed VOD/Series sync reports in account state/UI.
- Encoded playback credentials as URL path segments, rejected invalid playback hosts, restored player Back navigation to its originating destination, and added VOD/Series Paging error/empty/retry handling.
- Added focused library, parser, playback URL, and navigation tests. Verified with `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` (PASS, 54 tests, 0 failures, `BUILD SUCCESSFUL`). No git commit created.
- Reviewer follow-up hardened malformed season handling, forced requested Series ownership for episode rows, fixed hardware Back and Library Live origin handling, made category retry resubscribe, preserved catalog metadata through playback history, and moved VOD/Series sync dependencies behind domain contracts.
- Final reviewer follow-up prevents mixed malformed episode arrays and malformed VOD/Series item scans from deleting cached rows, and adds bracketed IPv6 host:port normalization. Verification: 57 tests, 0 failures, `BUILD SUCCESSFUL`.
- Refined Library and VOD/Series Browse surfaces with mixed-content artwork/type metadata, explicit Series episode selection, direct VOD movie playback, reliable category/paging retry and empty/error states, plus focused browse ViewModel coverage. Verification: 60 tests, 0 failures, `BUILD SUCCESSFUL`.
- Addressed reviewer findings by making Browse responsive on compact devices, exposing all categories via horizontal scrolling, clearing stale Library selections between sections, and adding explicit Series episode loading/error/retry states. Verification: 61 tests, 0 failures, `BUILD SUCCESSFUL`.
- Closed final reviewer findings: invalidated removed categories before paging, retained last-good rows on refresh failure, corrected favorite toggle labels, and cleared selected Library details when unfavoriting. Verification remains 61 tests, 0 failures, `BUILD SUCCESSFUL`.
- Closed final TV/selection findings: cleared catalog details after filtering, cleared removed recent-item details, and added deterministic TV category-rail focus. Verification remains 61 tests, 0 failures, `BUILD SUCCESSFUL`.
- Closed final compact Browse findings: bounded the narrow title/details panes and invalidated selected cards whose categories were removed. Verification remains 61 tests, 0 failures, `BUILD SUCCESSFUL`.
- Fixed non-live playback recovery to restore the current VOD/Series position after transient retry. Verification remains 61 tests, 0 failures, `BUILD SUCCESSFUL`.
- Completed practical VOD/Series release-readiness flow: added Series season selection with filtered episode actions, retained `/series` episode playback and `/movie` VOD playback wiring, added Library loading/error/retry states, and expanded tests. Verification: 63 tests, 0 failures, `BUILD SUCCESSFUL`.
- Closed final Browse usability findings: bounded Series episode actions with scrolling and made root navigation horizontally scrollable on compact screens. Verification remains 63 tests, 0 failures, `BUILD SUCCESSFUL`.
- Pre-release hardening: made encrypted profile writes atomic and durable, preserved fail-closed/quarantine behavior, tightened bracketed IPv6 host/port/path validation, and audited release configuration without enabling risky minification changes. Verification: 64 tests, 0 failures, `BUILD SUCCESSFUL`.
- Reviewer follow-up: profile-save failures now block session authentication, coroutine cancellation is preserved, recoverable player retries no longer surface as fatal UI errors, and VOD/Series category refreshes retain last-good data. Verification: 64 tests, 0 failures, `BUILD SUCCESSFUL`.
- Final reviewer follow-up: `XtreamAuthService` now rethrows `CancellationException` rather than swallowing cancellation as invalid response. Verification: 64 tests, 0 failures, `BUILD SUCCESSFUL`.
