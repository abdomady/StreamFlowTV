# ARCHITECTURE.md — StreamFlowTV

## Purpose
This document describes the **current** repository architecture and contracts (Milestones 0–3). It is based on implemented code, not speculative plans. `STATE.md` tracks verified build/test status and the exact next action.

## Module / Package Layout (current)
Single Android app module (`:app`), package root `com.streamflow.iptv`.

- `data/remote/` — OkHttp/Retrofit/Json primitives, remote config, Xtream auth and streaming catalog service.
- `data/local/` — Room entities/DAOs/database and local schema.
- `data/repository/` — live catalog sync, Room-backed catalog-read and user-library repository implementations, WorkManager sync worker.
- `domain/model/` — pure domain models used by use cases and UI state.
- `domain/repository/` — interfaces for catalog reads and user-library writes; UI ViewModels depend on these, not on Room.
- `domain/service/` — process-local `PlaybackActivitySignal` shared by player, UI, and sync worker.
- `domain/usecase/` — authentication and live/VOD/series catalog-sync/read orchestration.
- `data/security/` — nullable fail-closed profile credential cipher abstraction + Android Keystore AES/GCM implementation; Keystore failures never downgrade to plaintext.
- `player/` — isolated Media3 layer (player factory, datasource factory, recovery, dynamic URL builder, session).
- `ui/theme/`, `ui/live/`, `ui/catalog/`, `ui/account/`, `ui/library/`, `ui/player/`, `ui/shell/` — Compose screens, shared ViewModels, form-factor routing, and root navigation.

## Current Data Flows

### 1) Remote config resolution (`RemoteConfigRepository`)
- Source of truth order: in-memory cache → local file cache → remote JSON fetch → `RemoteConfig.fallback()`.
- Payload is decoded with lenient `kotlinx.serialization`, normalized (`http/https`, trim trailing slash, scheme-less host handling), and cached locally. Cache write failures are non-fatal.

### 2) Xtream authentication (`AuthenticateXtreamUseCase` + `XtreamAuthService`)
- Use case resolves candidate hosts (active + normalized backups + fallback) through `RemoteConfigDataSource`.
- `XtreamAuthService.authenticate()` executes `player_api.php` on an injected IO dispatcher and tolerates mixed-type/lenient server fields.
- Authentication and sync use cases accept an optional explicit host. The Add Server flow supplies a normalized host as the sole candidate; callers without an explicit host keep the remote-config/local-cache/fallback candidate list.
- Retry policy: retry on network/server/invalid-response/config errors; stop immediately on credential/account failures.

### 3) Live catalog sync (`LiveCatalogSyncRepository` + `XtreamCatalogService`)
- `XtreamCatalogService` streams Xtream JSON arrays item-by-item with `android.util.JsonReader`; it never loads a full array into RAM.
- Repository converts streamed domain items to Room entities and upserts in bounded batches (`50–1000`, default `250`).
- The **entire sync** (category stream, channel stream, stale-ID reads, and batched deletes) runs in one `database.withTransaction`, so a network failure rolls back every catalog write. Favorites and watch history are separate `stream_id`-keyed tables and are never touched by sync.
- Cancellation is rethrown; other failures become `SyncResult.Failure`.
- VOD/Series follow the same pattern: `VodCatalogSyncRepository`/`SeriesCatalogSyncRepository` use atomic transactions + stale-ID cleanup and never mutate favorites/watch history. Series episode scans are sequentially bounded, individually time-limited, and malformed/non-authoritative responses do not trigger stale deletion. Account sync invokes both use cases after live sync; an omitted series episode subset means all scanned series.
- Series episode cleanup counts exactly what it deletes: a suspend helper removes episodes absent from the scan's `(seriesId, season, episodeNum)` key set, and episodes cascaded from stale series are counted via `SeriesEpisodeDao.countForSeries()` before deletion. `SeriesSyncReport.episodesDeleted` is therefore a real count, not a hardcoded zero.

### 4) UI reads and user-library writes
- `RoomLiveCatalogReadRepository` implements `LiveCatalogReadRepository`: category observers, Paging 3 channel sources (category/all/FTS/category+FTS), favorite IDs, and recent IDs.
- `RoomUserLibraryRepository` implements `UserLibraryRepository`: metadata-backed favorite/recent observers, structured-key favorite toggle, recent deletion, and watch-history upsert. Sync use cases depend on domain sync/config contracts; concrete Room/remote repositories are injected at the composition root.
- Library identities use `(content_type, item_kind, stream_id)`; Series episodes use `SERIES_EPISODE` item kind and retain parent series/season/episode metadata. VOD and Series items are reconstructed without live-table joins.
- Entity-to-domain mapping lives in `data/repository/LiveEntityMapper.kt`; no Room imports remain under `ui/`.
- `LiveBrowseViewModel`, `LibraryViewModel`, and `PlayerViewModel` consume domain contracts. `AccountViewModel` receives domain use cases through its factory.

### 5) Playback URL contract
- `StreamUrlBuilder.buildSource()` builds URLs at play time (never persists redirected URLs): LIVE `/live/{user}/{pass}/{id}.{ts|m3u8}`, VOD `/movie/{user}/{pass}/{id}.{ext}`, series episode `/series/{user}/{pass}/{episodeId}.{ext}`. Credentials are encoded as URL path segments and invalid hosts fail rather than falling back to the default host.
- LIVE extensions come only from `LiveStreamFormat` (`ts` default, `m3u8` toggle/fallback). Non-live extensions are allowlisted (`mp4`, `m4v`, `mkv`, `avi`, `mov`, `webm`, `flv`, `wmv`, `mpg`, `mpeg`, `ogv`, `3gp`, `ts`, `m3u8`) after trim/dot-strip/lowercase, with `mp4` fallback for anything malformed or unknown.
- VOD and Series browse ViewModels use domain Paging/Flow repositories; Series selection observes episodes and launches episode IDs through the `/series` contract.
- `PlayerMediaSourceFactory` applies live configuration and TS/HLS failover only for LIVE; VOD/series are non-live and recovery retries the same sanitized source without live-window seeking or format toggling.

### 6) Player lifecycle and UI binding
- `MainActivity` is the composition root: it builds data services/domain use cases and injects ViewModel factories.
- `PlayerViewModel` owns a replaceable `StreamFlowPlayerSession` via `sessionFactory` and publishes it through `sessionFlow`; `AppShell` collects that flow so `PlayerSurface` rebinds after replacement.
- `onStop()` releases the Media3 player unless PiP is active or the Activity is changing configuration. On the next foreground, `onAppForeground()` recreates a released session and resumes the last request if playback was active when backgrounded.
- `PlaybackActivitySignal` is set by session/UI player listeners; `LiveCatalogSyncWorker` defers heavy sync while it is active.

## Contracts (current)

### Network / JSON contract
- `NetworkClientProvider` centralizes trust-all SSL compatibility, configurable User-Agent (`IPTVSmartersPro` default), timeouts, redirects/retry-on-connection-failure, and credential-redacting logs.
- Lenient JSON: `ignoreUnknownKeys`, `isLenient`, `coerceInputValues`, `explicitNulls=false`.
- Streaming endpoints:
  - `player_api.php?action=get_live_categories`
  - `player_api.php?action=get_live_streams`

### Remote config contract (`domain/model/RemoteConfig`)
- JSON keys: `active_host`, `backup_hosts[]`, `user_agent`.
- Normalization rejects non-http(s) schemes/malformed host:port, dedupes backups, and excludes the active host.

### Xtream auth contract
- Result: `XtreamAuthResult.Authenticated(XtreamAccountInfo)` or `XtreamAuthResult.Failure(error, message, httpCode?)`.
- `XtreamAccountInfo` carries status, expiry, connection limits, trial flag, allowed formats, server/stream base URLs, resolved host, and raw message.

### Local storage contract
- `AppDatabase` (`streamflowtv.db`, v3, schema exported to `app/schemas/`, forward-only `MIGRATION_1_2`/`MIGRATION_2_3`, downgrade-only destructive fallback).
- Tables: `live_categories`, `live_channels`, `live_channels_fts` (FTS4), `favorites`, `watch_history` (keyed by `(content_type, item_kind, stream_id)` with display metadata), plus VOD/series category/item/episode tables and FTS.
- DAOs expose Flow observers and Paging 3 `PagingSource` queries for channels/search/favorites/history, plus count queries (including `SeriesEpisodeDao.countForSeries()` used for accurate sync reporting).
- `FileServerProfileRepository` stores the active profile as app-private `filesDir/server_profile.json` (backup-excluded). Password is encrypted with `AndroidKeystoreCredentialCipher` (AES/GCM, `enc:v1:` prefix); encryption failure aborts the save, and unreadable/undecryptable files are moved to `server_profile.json.corrupt` so restore can start clean. Legacy plaintext is accepted on read and rewritten encrypted on the next save.

### UI/state contract
- One state model per feature in ViewModels; TV and mobile render the same models.
- TV safe zones: 48dp horizontal / 24dp vertical via `screenPaddingFor(formFactor)`.
- Player surface, seekbar, and timestamps are forced LTR via `LtrContent`.
- Player controls expose semantics/content descriptions; TV initial focus targets Play/Pause or Retry in error state.
- Cold launch with no authenticated `AccountSession` starts on the Add Server screen and triggers one saved-profile restore attempt; on success the session is rebuilt after re-validating credentials. Browse empty/error states are reachable only after a server is configured. The setup form collects Playlist Name, Host, Username, and Password.
- Restore and explicit sign-in share the same clear/keep rule: definitive credential/account/config failures clear the saved profile and session; network/server/invalid-response/unknown failures keep them.
- Library separates **Favorites** and **Recently Watched** into explicit sections (counts + active-section list) with a dedicated selected-item details pane; landscape uses side-by-side panes, portrait stacks list/details. Section state is UI/ViewModel-owned; data access remains behind `UserLibraryRepository`.
- Library presentation preserves structured identity while rendering content-type badges, optional artwork/category metadata, and Series season/episode details. VOD browse cards launch `/movie` playback; Series cards select and observe episodes, and only episode actions launch `/series` playback.
- Catalog UI uses a compact single-pane title/details flow on narrow widths, a two-pane flow on larger widths, a horizontally scrollable category rail, and a separate episode-state contract for loading, empty, error, and retry behavior.
- Catalog Paging uses only category IDs still present in the latest category emission; refresh failures do not replace non-empty cached pages, and Library favorite labels are derived from the structured composite key.
- Selection state is invalidated when catalog filters or Library membership change; TV Browse initial focus is explicitly requested on the first category control.
- Narrow catalog panes use bounded weights, and selected catalog items are retained only while their category remains in the current category emission.
- Playback recovery preserves `currentPosition` for non-live sources across retry; live sources continue seeking to the default live position when required.
- Series Browse state includes sorted available seasons, an explicit selected season, filtered visible episodes, and separate episode loading/empty/error/retry states. Selecting an episode passes its episode ID and extension to the existing `/series` playback contract.
- Library state includes Favorites/Recently Watched loading, ready, empty, and error states with retry, while mixed-content identity remains `(content_type, item_kind, stream_id)`.
- Root navigation is rendered as a horizontally scrollable rail so all destinations remain reachable on compact mobile widths; Series episode actions use a bounded scrollable list.
- `FileServerProfileRepository` serializes encrypted profile payloads through `AtomicFile`, flushes and syncs the file descriptor before commit, calls `failWrite` on exceptions, and removes stale atomic/quarantine artifacts during cleanup.
- `RemoteConfig.normalizeHostUrl()` accepts valid bracketed IPv6 hosts with optional ports and paths while rejecting empty ports, malformed suffixes, and invalid bracket content.
- Account authentication commits to `SessionStore` only after profile persistence succeeds; cancellation is rethrown. Player retry ownership stays in `StreamFlowPlayerSession`, and catalog category errors retain last-good categories for continuity.
- Xtream authentication preserves coroutine cancellation through the remote call boundary so cancelled ViewModel work cannot mutate authentication state as a synthetic auth failure.

## Build/Verification Contract
- Primary verification command: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain`.
- Current verified status is tracked in `STATE.md`; do not mark work complete unless that command passes.
