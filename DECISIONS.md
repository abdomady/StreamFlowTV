# DECISIONS.md — StreamFlowTV

## Architectural decisions (current)

- **Architecture/stack (locked by `PROJECT_RULES.md`):** Kotlin + Coroutines/Flow, MVVM + Clean Architecture (`data/domain/player/ui`), Jetpack Compose + Material3 + TV Compose, Room + SQLite FTS, Media3 (`androidx.media3`) only, OkHttp/Retrofit + kotlinx.serialization (lenient), Coil, WorkManager, zero Google Play Services.
- **Networking foundation (Milestone 1A):** Centralized `NetworkClientProvider` owns OkHttp + lenient JSON defaults. User-Agent is configurable (default `IPTVSmartersPro`) and injected at client creation; same client pattern must be reused for Retrofit/Media3 datasource wiring.
- **SSL compatibility decision:** Trust-all `X509TrustManager`/relaxed hostname verification is intentionally enabled for IPTV ecosystems with self-signed/expired certs and older Android devices (per project rules). This is a compatibility tradeoff; keep scope limited to required networking surfaces.
- **Remote config strategy:** Active host is fetched from a configurable remote JSON endpoint (placeholder constant until real endpoint exists), cached locally, and normalized (`http/https`, trim trailing slashes). Fallback order is remote -> cached -> default.
- **Xtream auth design:** `AuthenticateXtreamUseCase` resolves candidate hosts (active + backups) and retries only on network/server/invalid-response/config errors; credential/account failures are surfaced directly. Parsing is lenient for mixed-type server fields.
- **Manifest foundation:** Cleartext enabled, FileProvider configured for OTA APK staging, backup/data extraction excludes DB/sharedprefs/files/root to avoid leaking IPTV credentials/host config.
- **Documentation standardization (2026-12-14):** Use `AGENTS.md`, `ARCHITECTURE.md`, `MILESTONES.md`, `STATE.md`, `DECISIONS.md`, `CHANGELOG.md` as canonical root docs; keep `PROJECT_RULES.md` aligned (technical rules source) to avoid conflicting rule sets.

## Mistakes / mismatches caught and fixes

- **TV Compose vs Compose BOM mismatch (P1, Milestone 0):** `tv-material 1.0.1` was compiled against older Compose (1.6.x era) while BOM resolved Compose 1.10.x.
  - **Fix:** bumped to `tv-material 1.1.0` and kept BOM `2026.02.01` aligned.
- **Android TV discoverability missing (P1, Milestone 0):** Main activity had only `MAIN/LAUNCHER` and no leanback/touchscreen feature declarations/banner.
  - **Fix:** added `LEANBACK_LAUNCHER`, `uses-feature` entries (`leanback`, `touchscreen` required=false), and `android:banner` drawable.
- **KSP + AGP built-in Kotlin source-set issue (Milestone 0 build):** Initial build failed due to Kotlin source set/KSP registration behavior under AGP built-in Kotlin.
  - **Fix applied:** set `android.disallowKotlinSourceSets=false` in `gradle.properties`.
  - **Verification note:** This is an escape hatch; re-validate when the first Room `@Database` is added (confirm generated `*_Impl` is produced and remove the flag if no longer required).
- **Room schema export missing (P2):** No schema location configured for migration discipline.
  - **Fix:** added KSP args (`room.schemaLocation=$projectDir/schemas`, incremental, generateKotlin) and created `app/schemas/`.
- **Backup rules leaked future credentials by default (P2):** Template backup rules left DB/sharedprefs eligible for backup.
  - **Fix:** explicit excludes in `backup_rules.xml` and `data_extraction_rules.xml`.
- **ProGuard file referenced but missing (P2):** Release config referenced `proguard-rules.pro` that did not exist.
  - **Fix:** added `app/proguard-rules.pro` with baseline keeps for serialization/Room and safe OkHttp platform dontwarns.
- **Lifecycle Compose / Retrofit stack gaps (P2):** Missing `lifecycle-viewmodel-compose` / `runtime-compose` and Retrofit converter deps required by planned stack.
  - **Fix:** added catalog + app wiring for lifecycle compose artifacts and Retrofit + kotlinx-serialization converter.
- **PiP manifest foundation missing (P2):** Player lifecycle rule depends on PiP-aware behavior later.
  - **Fix:** declared `supportsPictureInPicture` and `configChanges` on `MainActivity` (no player logic yet).
- **Gradle heap under-provisioned (P2):** 2GB heap was tight for AGP/KSP/Compose; Kotlin daemon fallback observed.
  - **Fix:** increased Gradle heap to 4096m and set Kotlin daemon heap; daemon fallback still observed once but build/tests passed.

## Edge cases / gotchas discovered

- **Host normalization edge case (Milestone 1A):** A malformed scheme like `bad://` could be normalized into an invalid-looking `http://bad:` style host if scheme validation was too loose; backup dedupe also needed to exclude the active host after normalization.
  - **Fix:** tightened `normalizeHostUrl()` to reject non-http(s) schemes and malformed host:port values; `normalized()` now filters backups equal to normalized active host.
  - **Tests:** covered by `RemoteConfigTest` (including dedupe/fallback case that caught the issue).
- **Xtream response inconsistency (expected):** Auth responses may return ints/strings/null/"N/A"-like values for status/expiry/connections/formats.
  - **Fix:** flexible serializers + tolerant mapping/fallback extraction in `XtreamAuthService`.
  - **Tests:** covered by `XtreamAuthServiceParsingTest`.
- **Doc drift risk:** Duplicate/non-standard tracking filenames (`DECISIONS_AND_LESSONS.md`, `CHANGELOG_WORKLOG.md`) can diverge from rule references.
  - **Fix:** standardized to `DECISIONS.md` / `CHANGELOG.md` and aligned `AGENTS.md` / `PROJECT_RULES.md`.

## Milestone 1B decisions / findings

- **Room schema + IDs:** Added Room v1 schema (`app/schemas/.../1.json`) with `live_categories`/`live_channels` plus separate `favorites`/`watch_history` tables keyed by `stream_id` (integer) so catalog sync never mutates user data tables.
- **Streaming parse strategy:** `XtreamCatalogService` uses `android.util.JsonReader` to stream top-level JSON arrays item-by-item from OkHttp response bodies (no full-array DOM load), then maps leniently to domain models.
- **Atomic-ish sync behavior (superseded at Milestone 3 lock):** Milestone 1B upserted in per-batch transactions and deleted stale rows only after successful scans; a mid-stream failure could still expose already-committed batches. Milestone 3 lock review replaced this with one enclosing Room transaction (see below). Cancellation is still rethrown.
- **Worker/playback guard:** Added `LiveCatalogSyncWorker` skeleton and `PlaybackStateStore` process-local flag. Worker defers (`Result.retry()`) when playback is active or credentials are not yet wired (skeleton scope).
- **KSP/AGP verification (requested):** With Room entities/database added and KSP generating `AppDatabase_Impl`, forcing `-Pandroid.disallowKotlinSourceSets=true` fails under AGP built-in Kotlin (`Using kotlin.sourceSets DSL... not allowed`). Therefore `android.disallowKotlinSourceSets=false` remains required for this current AGP/KSP setup; re-check on AGP/KSP upgrades.

## Milestone 2 decisions / findings

- **Player isolation:** All Media3/player logic lives in `com.streamflow.iptv.player` (`PlayerFactory`, `PlayerMediaSourceFactory`, `StreamFlowPlayerSession`, `PlaybackRecoveryManager`, `StreamUrlBuilder`). No UI was added.
- **Datasource/UA/redirects:** Player uses `OkHttpDataSource.Factory` backed by the existing trust-all/redirect-following OkHttp client from `NetworkClientProvider`, with per-source `User-Agent` applied. Cross-protocol redirect handling is provided by OkHttp (`followRedirects`/`followSslRedirects` true) rather than a Media3 datasource-specific setter in this artifact version.
- **Dynamic URL + failover:** Live URLs are built dynamically at play time from host/credentials/`stream_id` (`.ts` default, `.m3u8` fallback/toggle). No redirected/final stream URL is persisted.
- **Low-latency/recovery:** `DefaultLoadControl` is tuned for ~1500ms startup buffer and low-latency live config (`target/min/max` offsets around 1500ms). `PlaybackRecoveryManager` retries up to 3 times per 90s window; `BehindLiveWindowException` triggers seek-to-default-live-edge + reprepare; other recoverable errors may toggle TS/HLS format.
- **AC3/EAC3/DTS reality check:** `DefaultRenderersFactory` uses `EXTENSION_RENDERER_MODE_PREFER` and `setEnableDecoderFallback(true)`. This uses platform/extension decoders when present but does **not** magically add DTS/AC3 software decode on devices lacking it. Real FFmpeg software fallback requires building Media3's `decoder-ffmpeg` extension from the same Media3 version/tag and bundling the resulting AAR/JNI libs for target ABIs; no prebuilt binaries are invented/bundled.
- **Lifecycle/wake discipline:** `StreamFlowPlayerSession` sets `FLAG_KEEP_SCREEN_ON` when playback is active/starting (`isPlaying || playWhenReady`), clears it on pause/error/give-up/release, marks the playback-active signal active/inactive (now `domain/service/PlaybackActivitySignal`, formerly `PlaybackStateStore`), and releases player resources on `onStop()` unless PiP mode is active. The core session was wired into UI lifecycle in Milestone 3.
- **Post-review fixes (same session):** synchronized `PlayerContextProvider.init()`, made session source/request refs volatile, counted recovery retries only after successful reprepare/setup, and used wake-lock sync on play/bind/recovery paths to avoid missing keep-screen-on when play starts before window bind.

## Milestone 3 decisions / lock-review findings

- **Shared UI with one state model:** TV and mobile render the same Compose screens and ViewModels; `screenPaddingFor(formFactor)` supplies 48dp horizontal / 24dp vertical safe margins on TV, and `LtrContent` isolates the player surface, seekbar, and timestamps.
- **Session ownership across lifecycle:** `PROJECT_RULES.md` still requires `player.release()` in `onStop()` unless PiP is active, so a released session cannot be reused. `PlayerViewModel` now owns a `sessionFactory` and exposes `sessionFlow`; on foreground it recreates the session, reattaches the listener, and resumes the last request if playback was active when backgrounded. `AppShell` collects `sessionFlow` so `PlayerSurface` rebinds to the replacement player. PiP and configuration changes keep the existing session.
- **Clean-architecture boundary:** UI ViewModels no longer import `data.*`. `domain/repository/LiveCatalogReadRepository` and `domain/repository/UserLibraryRepository` define the contracts; `RoomLiveCatalogReadRepository` and `RoomUserLibraryRepository` own DAO access and entity mapping (`data/repository/LiveEntityMapper.kt`). `AccountViewModel.Factory` receives domain use cases instead of constructing data-layer services. `PlaybackStateStore` moved to `domain/service/PlaybackActivitySignal.kt` so player/UI/worker all depend on a domain signal.
- **Atomic catalog sync:** streaming parse and bounded batch upserts remain, but the whole sync (category stream, channel stream, stale ID reads, and batched deletes) now runs inside one `database.withTransaction`. A network drop rolls back every catalog write and leaves favorites/watch history untouched. Deliberate tradeoff: the transaction can hold a short DB write lock during network streaming; staging-plus-short-commit is queued as a post-lock performance refinement.
- **Browse selection semantics:** initial browse shows all channels and no category is marked selected; the first category receives initial D-Pad focus. Selecting a category filters both normal paging and FTS search (`searchByNameInCategory`). If a sync removes the selected category, `effectiveCategoryId` resolves to null and the list falls back to all channels, matching the UI state.
- **Player UI states:** retry gets initial focus in error state, timestamps use tabular/monospace formatting, controls have semantics/content descriptions, and seek targets are clamped to duration or live edge.
- **Lock review:** first reviewer pass found four real issues (player recovery, UI-to-Room coupling, partial-catalog sync, TV safe zone) plus stale docs. All code findings were fixed; second pass found a category/search mismatch, fixed via category-scoped FTS and explicit selection. Final pass reported **no lock blocker** and noted only one recoverable stale-selection P2, which was then also fixed by sharing `effectiveCategoryId` between paging and UI state. Reviewer model: `github-copilot/auto#intelligence` (default free model was rate-limited).
- **Queued post-lock refinements (not Milestone 3 blockers):** Add-Server-first flow, full Xtream fields with host:port UX, receiver/category layout refinements, landscape polish, extra media metadata/richer playback badges, additional ViewModel/UI tests, and staged catalog staging to shorten the sync transaction.

## Post-Milestone 3 slice 1 — Add-Server-first entry

- **Entry routing:** `AppShell` initializes on `ACCOUNT` when `SessionStore.session.value.isAuthenticated` is false. Browse, its EMPTY state, and its ERROR state are only reachable with an active session; a guard effect sends the UI back to Add Server if the session is ever absent. Back from Add Server is disabled until setup succeeds, so a cold launch never lands on an empty unconfigured channel list.
- **Session scope:** `SessionStore` remains the process-local active-server contract. A cold process start has no session, so Add Server is intentionally shown again; persisting credentials was not added in this slice.
- **Complete Xtream fields:** `AccountUiState` and `AccountPanel` carry Playlist Name, Host, Username, and Password. `AccountSession` carries `playlistName` so the active playlist can be shown after setup. Host uses a bounded scrollable panel so all four fields remain reachable on TV.
- **Explicit host vs remote config:** `AuthenticateXtreamUseCase` and `SyncLiveCatalogUseCase` take an optional normalized `host`. When supplied, it is the sole candidate for that operation; the existing remote-config/local-cache/fallback candidate flow remains for callers without an explicit host. This keeps user-entered servers deterministic and leaves background sync behavior unchanged.
- **Host normalization:** The UI validates with `RemoteConfig.normalizeHostUrl`, the same domain helper used by auth and catalog services. `panel.example.com:8080`, `http://panel.example.com:8080/`, and a scheme-less host without a port all normalize cleanly; malformed input is rejected before any network call.
- **Setup outcomes:** Auth failure clears the session and keeps the user on Add Server with the error. Sync failure retains the authenticated session and routes to Browse with `browseViewModel.reportError(...)` so the error state is shown. Sync success with zero channels routes to Browse and lets the existing empty state appear; this preserves "empty channels" only after a server was configured and an attempt completed.
- **Follow-ups (not in this slice):** Persisting a non-sensitive server profile across cold launches, richer multiple-server management, and a sync retry action from the Browse error panel.

## Milestone 4 slice 2 — Library & content section separation

- **Explicit sections:** `LibraryUiState` now carries a `LibrarySection` (`FAVORITES` / `RECENT`) and `visibleItems` derived from that section. Favorites and Recently Watched are rendered as separate section choices with counts; only the active section's list is shown, preventing mixed rows.
- **Details separation:** A dedicated "Selected item" panel shows the selected channel and actions (Play, add/remove favorite, remove from recent when applicable) plus membership text. This keeps list browsing separate from item actions.
- **Orientation/form-factor behavior:** Landscape uses a two-pane row (section list + details) to avoid stacked clutter; portrait stacks list then details with bounded list height. Section/action controls keep >=48dp touch targets and remain D-Pad/focusable via existing `SelectableRow`/button components.
- **Clean boundary preserved:** `LibraryViewModel` still depends only on `UserLibraryRepository` (domain) and exposes UI state/events; no `data.*`/Room imports were added to `ui/**`.
- **Follow-ups (previously deferred):** richer VOD/Series artwork and metadata surfaces remain secondary; the core mixed-content library identity and reconstruction contract is now implemented.

## 2026-12-16 — VOD/Series integration audit fixes

- **Structured library identity:** `(content_type, item_kind, stream_id)` is used instead of treating every numeric ID as a bare stream ID. `SERIES_EPISODE` is separate from `SERIES`, and library rows persist display metadata plus parent series/season/episode fields. This avoids collisions between provider series IDs, episode IDs, Live IDs, and VOD IDs.
- **Safe episode cleanup:** Only a `get_series_info` response containing an `episodes` object is authoritative. `{"episodes":{}}` deletes stale episodes intentionally; malformed/missing episode payloads preserve existing rows. Episode requests are sequentially bounded, time-limited, and counted as per-series failures.
- **Playback URL safety:** `HttpUrl.addPathSegment` encodes credentials. Invalid playback hosts throw instead of silently selecting the remote-config default host.
- **Navigation contract:** The shell stores the player origin and returns to that destination after Back; a pure helper is unit-tested for Live, VOD, Series, Library, and unauthenticated cases.
- **Browse state contract:** VOD/Series screens distinguish catalog errors, paging errors, empty catalogs, and empty searches, expose paging retry, and do not render a Play action for a Series container.
- **Reviewer follow-up:** A response containing `episodes` is authoritative only when every season value is an array and at least one parsed episode exists, unless the object is explicitly empty. The requested series ID is authoritative over provider episode fields to prevent cross-series contamination. Hardware Back uses the same origin helper as the player surface.
- **Catalog safety:** VOD/Series stale deletion is skipped whenever item parsing reports invalid entries; retaining cached rows is safer than interpreting a partial provider response as authoritative. Bracketed IPv6 hosts parse their bracketed address and optional port separately.
- **Library/catalog refinement:** Library rows use the structured composite identity for Compose keys and show content type, artwork, category, and Series season/episode metadata. Series containers remain selection-only; only VOD cards and Series episodes expose playback actions.
- **Responsive browse state:** Catalog titles/details use a compact single-column layout below the compact-width threshold and a two-pane layout on larger surfaces. Categories are presented in a horizontally scrollable rail, and episode loading is distinct from empty/error with its own retry action.
- **Catalog consistency:** Selected category IDs are validated against current categories before Paging queries; refresh errors preserve already-loaded rows and expose inline retry. Favorite actions derive their Add/Remove label from structured Library identity.
- **Selection/focus consistency:** Browse selection is cleared when its filter context changes, Library selection is cleared when the active item is removed, and TV Browse targets the first category control for initial D-pad focus.
- **Compact browse bounds:** Narrow Browse panes share bounded weighted space so the title list cannot push the selected-details panel outside the viewport; selected cards are also filtered against current category membership.
- **Non-live recovery:** Playback retries preserve the current VOD/Series position across stop, source recreation, and prepare; live retries continue to use live-window recovery semantics.
- **Series browse hierarchy:** Episodes remain provider-normalized domain rows, while UI state derives sorted season IDs and filters episode actions by an explicit selected season. This avoids duplicating season entities before device/provider validation.
- **Library resilience:** Favorites and watch-history observation failures are represented as UI error state with retry; empty is only shown after successful observation.
- **Compact navigation:** Root destinations use a horizontally scrollable navigation rail rather than relying on intrinsic button widths that can overflow narrow mobile screens.
- **Profile durability:** `FileServerProfileRepository` uses AndroidX `AtomicFile`, UTF-8 payload bytes, flush, and `fd.sync()` before `finishWrite`; failed writes call `failWrite` and do not weaken encryption or quarantine semantics.
- **IPv6 normalization:** Bracketed hosts must contain IPv6 punctuation/characters, optional ports must be numeric 1–65535, and empty/malformed suffixes are rejected while URL paths remain supported.
- **Authentication durability:** Successful authentication does not update `SessionStore` until encrypted profile persistence succeeds; cancellation remains cooperative and is never converted into a successful sign-in.
- **Playback recovery ownership:** `StreamFlowPlayerSession` owns retry decisions and exposes recovery-in-progress state so `PlayerViewModel` does not publish the same recoverable Media3 error as a fatal playback failure.
- **Catalog refresh resilience:** VOD and Series category flows replay their last successful category list when a later observation fails, while retaining an explicit retryable error state.
- **Network cancellation:** `XtreamAuthService` treats coroutine cancellation as control flow and rethrows it; only I/O and unexpected non-cancellation exceptions become authentication failures.

## Open planning notes / risks to carry forward

- **AC3/EAC3/DTS (FFmpeg software decode):** Required by rules for Chinese TV compatibility. Stock Media3 modules do not provide a published ffmpeg decoder artifact; Milestone 2 must plan either vendored `media3-decoder-ffmpeg` build pinned to the exact Media3 version or another explicit software-decode strategy + capability matrix.
- **Version freshness:** Core stack is aligned and building, but some dependencies (Media3/Room/Paging/Work/core-ktx/Coil line) are not latest stable; revisit deliberately with compatibility testing (especially Media3 + TV Compose + Compose BOM).
- **Backup policy:** Current backup exclusions are intentionally strict (protect credentials/config/DB). Revisit only with a deliberate allowlist if UX requires it.
- **`android.disallowKotlinSourceSets=false`:** required for current AGP built-in Kotlin + KSP Room generation setup (verified in Milestone 1B); revisit on toolchain upgrades.

## 2026-12-16 - VOD and Series UI/application wiring

- AppShell owns Live/VOD/Series destinations; catalog ViewModels use only domain repositories/use cases.
- VOD and Series use separate Paging/FTS state; Series observes episodes for the selected series.
- Account sync runs live, then VOD, then Series. Empty episode input means all scanned series.
- Catalog favorites and playback history pass VOD or SERIES content types; playback delegates to the existing URL builder and Media3 session.

## 2026-12-16 - Post-M3 server-profile persistence (minimal, backup-excluded) — SUPERSEDED by the hardening decision below
- Persist active server profile in app-private filesDir JSON via data-layer FileServerProfileRepository (no UI data.* imports) including playlist name, normalized host, username, password, allowed formats, and lastUsedEpochMs.
- Restore is triggered once from AppShell when no authenticated session exists; AccountViewModel re-validates auth before restoring SessionStore.
- On restore/auth failure: clear saved profile only for invalid credentials/disabled/expired/config-missing auth; keep saved profile for network/server/unknown failures so transient outages do not wipe credentials.
- Security note: credentials remain backup-excluded by existing backup/data-extraction rules, but password is not yet encrypted with Keystore/EncryptedSharedPreferences (follow-up).


## 2026-12-16 - Post-M3 server-profile persistence + credential hardening
- Persist active server profile in app-private filesDir/server_profile.json via data-layer FileServerProfileRepository (no UI data.* imports) including playlist name, normalized host, username, password, allowed formats, and lastUsedEpochMs.
- Credential hardening: password is encrypted at rest with AndroidKeystoreCredentialCipher (AndroidKeyStore AES/GCM, randomized IV, enc:v1: prefix). FileServerProfileRepository encrypts on save and decrypts on load; undecryptable payloads fail closed (load returns null) so corrupted/tampered secrets do not silently become credentials, and the unreadable file is quarantined so restore can restart cleanly. Legacy plaintext values are accepted by the cipher for backward compatibility and will be stored encrypted on next save.
- Storage remains backup-excluded by existing data_extraction_rules.xml/backup_rules.xml (file/db/sharedprefs/root excluded). No credentials are logged.
- Restore is triggered once from AppShell when no authenticated session exists; AccountViewModel re-validates auth before restoring SessionStore.
- On restore/auth failure: clear saved profile/session only for invalid credentials/disabled/expired/config-missing auth; keep saved profile for network/server/unknown failures so transient outages do not wipe credentials.

## 2026-12-16 - Post-M3 VOD/Series foundation (domain/data/playback, no UI)
- Domain use cases added as clean entry points (no UI wiring): SyncVodCatalogUseCase, SyncSeriesCatalogUseCase (explicit host or remote-config candidate fallback, retryable-host behavior matching live sync), and read use cases (ObserveVodCategoriesUseCase/PageVodItemsUseCase, ObserveSeriesCategoriesUseCase/PageSeriesItemsUseCase/ObserveSeriesEpisodesUseCase) over existing Room-backed repositories.
- VOD/Series sync repositories remain atomic (Room transaction, batched upserts, stale-ID cleanup after successful scan) and do not mutate favorites/watch history.
- Playback URL contract extended in StreamUrlBuilder: LIVE keeps /live/{u}/{p}/{id}.{ts|m3u8} with existing toggle/recovery; VOD uses /movie/{u}/{p}/{id}.{ext}; series episode uses /series/{u}/{p}/{episodeId}.{ext}. VOD/series container_extension is normalized (trim/dot/lowercase) with fallback to mp4. Player/recovery treat VOD/series as non-live (no live offset config, no behind-live-window reset, no TS/HLS format fallback toggle).
- Not wired in this slice (follow-up): VOD/Series sync invocation from account/startup/worker and any VOD/Series UI/screens.

## 2026-12-16 - Targeted audit + hardening decisions (profile / sync / playback)

- **Fail-closed cipher contract:** `ProfileCredentialCipher.encrypt()` returns `String?`; `AndroidKeystoreCredentialCipher` wraps Keystore/cipher operations in `runCatching` and returns null when unavailable. Nothing about the secret is logged. `FileServerProfileRepository` converts null into a controlled `IllegalStateException` before any file is written, so a broken Keystore never downgrades to plaintext-at-rest. Existing ViewModel `runCatching { saveProfile(...) }` call sites keep this non-fatal.
- **Quarantine instead of silent delete or infinite retry:** an existing profile file that is blank, malformed, or undecryptable is renamed to `server_profile.json.corrupt` (one slot; an older quarantine is replaced first), and `loadActiveProfile()` returns null so the Add Server flow can recover. A fresh successful save loads normally. `CancellationException` is rethrown explicitly because `runCatching` would otherwise treat cancellation as corruption and quarantine a healthy file. Tradeoff: a temporarily unavailable Keystore also routes to re-setup; the old ciphertext is retained in the quarantine file rather than destroyed, and real-device Keystore coverage is a follow-up.
- **One clear/keep rule for both entry points:** `restoreSavedProfile()` and `signInAndSync()` now share `XtreamAuthError.shouldClearSavedProfile()`. Only INVALID_CREDENTIALS / ACCOUNT_DISABLED / ACCOUNT_EXPIRED / CONFIG_MISSING clear the saved profile and session; NETWORK / SERVER_ERROR / INVALID_RESPONSE / unknown failures keep both. For transient sign-in failures the displayed `account` is also preserved so the UI does not contradict a still-authenticated session.
- **Episode deletion reporting:** `deletedEpisodes` is now the actual number removed. A small `suspend countAndDeleteStaleEpisodes()` helper deletes unseen rows and returns their count (unit-testable without Room), and episodes cascaded from stale series are counted through a new `SeriesEpisodeDao.countForSeries()` query before `deleteBySeriesId()`. The previous hardcoded `0` and the harness that copied it were both corrected.
- **Container extension allowlist:** only a fixed set of safe container tokens may enter a VOD/series URL path segment; anything else (queries, path fragments, unknown containers, blank values) falls back to `mp4`. LIVE URL construction still uses only `ts`/`m3u8` from `LiveStreamFormat` and is unaffected.
- **Mistakes caught during this audit:** (1) `runCatching` in profile load swallowed `CancellationException`; (2) stale-episode count was hardcoded to `0` and the JVM harness duplicated the bug instead of catching it; (3) initial helper used a non-suspend callback for a Room suspend delete (compile error); (4) extension normalization alone allowed malformed server values such as `mp4?token=x` into URLs.
- **Deliberately not changed (follow-ups, not silent omissions):** Mutex-atomic restore guard; episode sync for requested series absent from the current catalog scan; playback-position preservation on non-live retry; constructor-injected Context for `PlayerMediaSourceFactory`; bracketed IPv6 `host:port` normalization; durable profile writes via `AtomicFile`/`fd.sync()`; TOFU/pinning for the project-mandated trust-all SSL compatibility mode; instrumented Keystore and Room migration tests.
