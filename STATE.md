# STATE.md — StreamFlowTV

## Current stop point (exact)
- **Milestone 0 (Project Foundation):** Completed.
- **Milestone 0 P1/P2 foundation fixes:** Completed (TV Compose/BOM alignment, TV launcher manifest/banner, Room schema export config, proguard rules file, lifecycle-compose + Retrofit stack deps, PiP/configChanges manifest foundation, backup exclusions, Gradle heap increase).
- **Milestone 1A (Networking + Remote Config + Lenient Xtream Auth):** Completed.
- **Documentation standardization:** Completed (canonical root docs standardized to `AGENTS.md`, `ARCHITECTURE.md`, `MILESTONES.md`, `STATE.md`, `DECISIONS.md`, `CHANGELOG.md`; old duplicate docs removed after content transfer).
- **Milestone 1B (Room Database, Streaming JSON Sync, Paging/FTS, WorkManager Sync Skeleton):** Completed.
- **Milestone 2 (Media3 Player Core):** Completed (core player package only; no UI screens, no video UI).
- **Milestone 3 (Dual UI — TV + Mobile):** Completed **(locked on current Slice 1 + Slice 2 state)** after lock review and P1/P2 fixes.

### Milestone 3 artifacts present
- `ui/theme/` — shared dark-cinema tokens, device-form-factor routing, 48dp/24dp TV safe-zone padding, and LTR isolation wrapper.
- `ui/live/` — Live TV browse with categories, channels, FTS search, Paging 3, loading/error/empty/ready states, and D-Pad focus handling.
- `ui/account/` — Xtream sign-in + catalog sync screen and `AccountViewModel`.
- `ui/library/` — Favorites/Recent panel backed by `stream_id`-keyed Room tables through `UserLibraryRepository`.
- `ui/player/` — Media3 player screen, transport controls, `.ts`/`.m3u8` toggle, reconnect/error feedback, and LTR seekbar/timestamps.
- `ui/shell/AppShell.kt` + `MainActivity.kt` — shared navigation and lifecycle/PiP/window-binding wiring.
- `domain/repository/` + `data/repository/Room*Repository.kt` — clean-architecture boundary for catalog reads and user-library writes; no Room imports remain under `ui/`.
- `domain/service/PlaybackActivitySignal.kt` — process-local playback-active signal shared by player, UI, and sync worker.
- Focused tests: `ui/account/AccountViewModelTest`, `ui/session/SessionStoreTest`, plus existing player/network/database tests.

### Lock-review fixes applied in this session
- Player session is recreated and rebound after a normal background/return cycle; `PlayerViewModel` owns the replacement via `sessionFactory`/`sessionFlow`, while `MainActivity` still releases on `onStop()` unless PiP/config-change.
- UI ViewModels now depend on domain repositories/interfaces; Room entities and mappers stay in `data/`.
- Catalog sync now runs streaming parse, batched upserts, and stale-row deletion inside one Room transaction, preventing a partial catalog on network failure.
- TV player uses `screenPaddingFor(formFactor)` instead of generic padding.
- Browse selection is explicit: initial browse shows all channels with no category falsely highlighted; first category gets initial focus; search is scoped to the selected category; stale selections fall back to all channels.

### Post-Milestone 3 slice 1 (Add-Server-first + complete Xtream fields) — Completed
- `AppShell` starts on the Add Server screen when `SessionStore` has no authenticated session; Browse/Empty/Error states are reachable only after a server has been configured. Back from setup is disabled until a server is active.
- `AccountPanel` now collects Playlist Name, Host, Username, and Password. Host accepts `host:port`, scheme-less hosts, and full URLs; the helper text states this explicitly.
- `AccountViewModel` normalizes the host with `RemoteConfig.normalizeHostUrl`, passes it to auth and sync use cases, and stores `playlistName` in `AccountSession`.
- Auth/sync use cases accept an optional explicit host. A supplied host is used as the only candidate; calls without a host retain the remote-config candidate flow.
- Focused tests cover normalized `host:port` wiring, invalid-host short-circuiting, playlist-name session storage, and existing failure paths.

### Milestone 4 slice 2 (Library & content section separation) — Completed
- `LibraryScreen` now separates content into explicit **Favorites** and **Recently Watched** sections with section counts and a single active section list (items are not mixed).
- A dedicated **Selected item** details pane shows play/favorite/recent actions and clarifies which section(s) the selected channel belongs to.
- Layout is orientation-aware: landscape uses side-by-side list/details panes; portrait stacks section list then details. TV/mobile focus targets and >=48dp action targets are preserved.
- `LibraryViewModel`/`LibraryUiState` expose explicit section selection (`LibrarySection`) and visible-items derivation; no `data.*`/Room imports were added to `ui/**`.
- Focused unit test added: `LibraryViewModelTest` (default section, section switching without mixing, repository delegation).

## Verified build/test status
- **Last verified command:** `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain`
- **Result:** PASS (2026-12-16, pre-release hardening pass). `BUILD SUCCESSFUL` (45 actionable tasks; Kotlin daemon fallback used). Earlier attempts in the broader session failed fast on source/test errors; they were fixed before the final passing command.
- **Verification date (local run):** 2026-12-16. Test report (`app/build/test-results/testDebugUnitTest/TEST-*.xml`): 15 suites / 64 tests, 0 failures, 0 errors, 0 skipped.
- **Final hygiene checks:** No Kotlin file under `app/src/main/java` or `app/src/test/java` is 350+ lines (104 Kotlin files total); no `com.streamflow.iptv.data.*` or `androidx.room.*` imports remain under `ui/**`.
- **Notes:** Kotlin compile daemon fell back to non-daemon compilation; Gradle emitted JDK/`sun.misc.Unsafe` deprecation warnings and existing Android API deprecation warnings in `MainActivity.kt`/`Theme.kt`, but unit tests and debug assembly completed successfully. No git commit was created; this workspace is not a git repository.

## Exact next action
- **Milestone 4 VOD/Series UI refinement:** Series season/episode selection, playback actions, and Library loading/error states are implemented and verified.
- Remaining work before device testing is release hardening and real-provider/device validation; no device testing was performed in this task.

## Constraints/reminders
- No git commit unless explicitly requested.
- Keep every Kotlin file < 350 lines; no `// ...` or placeholders.
- `android.disallowKotlinSourceSets=false` is currently required for AGP built-in Kotlin + KSP-generated Room sources in this project setup (verified by failing build when forced true); re-check on AGP/KSP upgrades.


## 2026-12-16 - VOD and Series integration

- Added Live/VOD/Series navigation, Paging/FTS browse state, account sync sequencing, content-type-aware catalog actions, and VOD/Series playback.
- Series sync with no explicit episode subset now covers all scanned series.
- Verified with `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain`: 54 tests, 0 failures, build successful.
- Remaining follow-ups: real-device focus/provider playback validation and richer VOD/Series library presentation.

## 2026-12-16 - Audit findings fixed

- Library storage is now Room v3 and uses `(content_type, item_kind, stream_id)` keys with title/art/category/container and Series episode metadata. Live, VOD, Series, and Series episode favorites/history are reconstructed directly from metadata; UI selection keys include all identity components.
- Series episode sync accepts `{"episodes":{}}` as authoritative empty data, rejects malformed/incomplete payloads without stale deletion, applies a 45-second per-series bound, and isolates episode-series failures while reporting them.
- Playback credentials are encoded as URL path segments and invalid hosts fail closed. Player Back returns to the originating Live/VOD/Series/Library destination.
- VOD/Series browse states expose category errors, paging retry, empty search results, and no longer offer Play for non-playable Series cards.
- Verified with `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain`: PASS, `BUILD SUCCESSFUL`, 57 tests completed with 0 failures. Kotlin daemon connection warnings caused the documented compiler fallback; compilation and tests succeeded. No commit created.
- Reviewer follow-up fixes: malformed season payloads are non-authoritative, requested Series IDs override conflicting payload IDs, hardware Back and Library-launched Live playback preserve player origin, category retry recreates category observation, and VOD/Series library metadata is retained. Domain sync use cases now depend on domain contracts.
- Final reviewer follow-up: mixed malformed episode arrays preserve cached episodes; malformed VOD/Series item scans no longer trigger stale deletion; bracketed IPv6 host:port normalization is supported.
- Library and VOD/Series browse refinement is implemented: mixed-content rows show artwork/type/episode metadata, Series containers do not expose direct Play, category/paging retry and empty/error states are explicit, and focused ViewModel tests cover filters, selection, episodes, and category failure.
- Reviewer follow-up completed: compact Browse uses a single-column layout, all categories are horizontally scrollable, Library section changes clear selection, and Series episode loading/error/retry states are explicit.
- Final reviewer follow-up completed: removed categories are invalidated before paging, last-good catalog rows remain visible during refresh errors, favorite actions show Add/Remove correctly, and unfavoriting the selected Library item clears its details.
- Final TV/selection follow-up completed: filtering/category changes clear catalog details, removing recent items clears the active details pane, and TV Browse requests deterministic initial focus on the category rail.
- Final compact browse follow-up completed: title and details panels receive bounded weighted space on narrow layouts, and selected cards are invalidated when their categories disappear.
- Final playback follow-up completed: non-live recovery captures and restores the current VOD/Series position after retry; live recovery retains default live-window behavior.
- Verified with `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain`: PASS, `BUILD SUCCESSFUL`, 61 tests completed with 0 failures. No commit created.
- Series Browse now exposes sorted season selection and filters episode actions to the selected season; Library now has explicit loading/error/retry states for Favorites and Watch History.
- Final browse navigation follow-up completed: Series episode actions use a bounded scrollable list, and the root navigation rail is horizontally scrollable on compact mobile widths.
- Verified with `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain`: PASS, `BUILD SUCCESSFUL`, 64 tests completed with 0 failures. No commit created.

## 2026-12-16 - Post-M3 data-slice implementation (requested; not a milestone close)

- **Server profile persistence / restore (partial; later hardened below):** Added FileServerProfileRepository (data layer) storing active profile JSON in app-private `filesDir` (server_profile.json) with normalized host/username/password/allowed formats/lastUsedEpochMs. AccountViewModel now loads/restores on launch trigger, re-validates via Xtream auth, updates SessionStore on success, and clears saved profile only on invalid-auth/config failures (network/server failures keep saved profile). AppShell triggers one restore attempt when no active session exists. Keystore encryption was added in the subsequent post-M3 hardening slice.
- **Room v2 + content-type keys:** Confirmed existing Room schema v2 (AppDatabase version 2) and MIGRATION_1_2 cover favorites/watch_history composite keys (content_type, stream_id) and VOD/Series tables/indexes/FTS. Added JVM test MigrationsTest asserting migration SQL contains key/content-type/VOD/Series/FTS statements (not an instrumentation Room migration test).
- **VOD/Series domain/data (partial):** Added RoomVodCatalogRepository / RoomSeriesCatalogRepository (Paging/Flow/FTS-backed reads) and VodCatalogSyncRepository / SeriesCatalogSyncRepository (atomic transaction sync + stale cleanup; no favorites/watch-history mutation). Extended XtreamCatalogService with VOD/series info fetch support (get_vod_info, get_series_info) and tolerant VOD details/series-episode parsing. No VOD/Series UI/use-case wiring added.
- **Tests/verification:** Added/updated focused tests (FileServerProfileRepositoryTest, AccountViewModelTest restore cases, XtreamCatalogServiceParsingTest VOD/series parsing, MigrationsTest, VodSeriesCatalogSyncRepositoryTest). Verified with .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain (PASS, BUILD SUCCESSFUL).

## 2026-12-16 - Targeted audit + hardening pass (requested; no UI work)

- **Profile file recovery:** `FileServerProfileRepository.loadActiveProfile()` now rethrows `CancellationException` (it was previously swallowed by `runCatching`) and quarantines unreadable bytes to `server_profile.json.corrupt` instead of returning null forever on bad data. Quarantine replaces a prior corrupt file, is removed by `clearActiveProfile()`, and never logs the password. Save fails closed when the cipher cannot encrypt (no plaintext is ever written).
- **Keystore guard:** `ProfileCredentialCipher.encrypt()` is nullable; `AndroidKeystoreCredentialCipher` wraps all Keystore/cipher operations in `runCatching` and returns null on failure without logging secrets. Repository turns that into a controlled `IllegalStateException` caught by existing ViewModel call sites.
- **Sign-in parity:** `AccountViewModel.signInAndSync()` now uses the same clear/keep predicate as restore: only INVALID_CREDENTIALS / ACCOUNT_DISABLED / ACCOUNT_EXPIRED / CONFIG_MISSING clear the saved profile and session; NETWORK / SERVER_ERROR / INVALID_RESPONSE / unknown keep them.
- **Series sync accounting:** `deletedEpisodes` is now the real count. A suspend helper deletes stale per-series episodes and returns their count, and episodes cascaded from stale series are counted via a new `SeriesEpisodeDao.countForSeries()` query before deletion.
- **Playback URL safety:** `StreamUrlBuilder` allowlists non-live `container_extension` values (mp4/m4v/mkv/avi/mov/webm/flv/wmv/mpg/mpeg/ogv/3gp/ts/m3u8) with `mp4` fallback; LIVE `.ts`/`.m3u8` construction is unchanged.
- **Tests added:** corrupt/malformed/undecryptable profile quarantine + recovery, encryption-unavailable fail-closed save, transient sign-in failure keeping profile/session, extension allowlist/fallback, and stale-episode count helper + harness semantics.
- **No VOD/Series UI, no visual redesign, no git commit.**

## Open planning notes / risks to carry forward

- **Credential storage:** Password is encrypted at rest with Android Keystore AES/GCM, profile writes use `AtomicFile` plus flush/`fd.sync()`, and unreadable profile files are quarantined. Remaining follow-up: real-device/instrumentation coverage for the Keystore cipher and power-loss simulation.
- **VOD/Series follow-ups:** browse/account/playback wiring and practical season/episode/library presentation are complete for this slice; background worker scheduling and real-device/provider validation remain.
- **Migration confidence:** MigrationsTest is SQL-shape only; add instrumentation migration/DAO tests for real SQLite behavior.
- **Audit follow-ups (not fixed in this pass):** `AccountViewModel.restoreSavedProfile()` check-then-set of `isRestoring` is not Mutex-atomic (low risk from Main thread, but two rapid calls could double-restore); `SeriesCatalogSyncRepository` only syncs requested episode series that also appear in the current series scan; `PlayerMediaSourceFactory` still depends on lazily initialized `PlayerContextProvider`.
- **SSL tradeoff:** `NetworkClientProvider` still uses trust-all TLS + permissive hostname verification per project rules; TOFU/pinning and a user-visible warning remain a separate hardening milestone.
- **AC3/EAC3/DTS (FFmpeg software decode):** Required by rules for Chinese TV compatibility. Stock Media3 modules do not provide a published ffmpeg decoder artifact; Milestone 2 must plan either vendored media3-decoder-ffmpeg build pinned to the exact Media3 version or another explicit software-decode strategy + capability matrix.
- **Version freshness:** Core stack is aligned and building, but some dependencies (Media3/Room/Paging/Work/core-ktx/Coil line) are not latest stable; revisit deliberately with compatibility testing (especially Media3 + TV Compose + Compose BOM).
- **Backup policy:** Current backup exclusions are intentionally strict (protect credentials/config/DB). Revisit only with a deliberate allowlist if UX requires it.
- **android.disallowKotlinSourceSets=false:** required for current AGP built-in Kotlin + KSP Room generation setup (verified in Milestone 1B); revisit on toolchain upgrades.

## 2026-12-16 - Pre-release hardening pass

- Profile persistence now writes encrypted JSON through `AtomicFile`, flushes and calls `FileDescriptor.sync()` before commit, and fails/cleans up safely on write errors. Existing encryption fail-closed behavior and `.corrupt` quarantine/cleanup remain intact.
- Host normalization now validates bracketed IPv6 syntax/characters, optional ports, empty ports, malformed suffixes, and IPv6 paths. Added focused edge-case assertions.
- Release configuration audit found the existing debug assembly/release setup is internally consistent; minification remains disabled intentionally because enabling it was outside this requested risk scope. No device/emulator testing was run.
- Verified with `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain`: PASS, `BUILD SUCCESSFUL`, 64 tests, 0 failures. No git commit created.
- Account persistence failures no longer authenticate the in-memory session, cancellation is rethrown instead of swallowed, recoverable player errors are hidden from fatal UI state, and category refresh failures preserve last-good categories.
- `XtreamAuthService.authenticate()` now also rethrows `CancellationException` instead of converting cancellation into an invalid-response result.
- Verified with `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain`: PASS, `BUILD SUCCESSFUL`, 64 tests, 0 failures. No git commit created.
