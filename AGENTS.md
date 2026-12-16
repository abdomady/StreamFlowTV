# AGENTS.md — StreamFlowTV

This file defines mandatory agent workflow rules for this repository.  
Technical/product constraints are defined in `PROJECT_RULES.md` and must be followed; if any conflict is found, stop and resolve the conflict in docs before coding.

## Scope & Workflow
- Work only on the milestone/task requested. Do not start the next milestone's feature code unless explicitly asked.
- Before coding, read `PROJECT_RULES.md`, `ARCHITECTURE.md`, `MILESTONES.md`, and `STATE.md` (and `DESIGN.md` before any UI work).
- No git commits unless explicitly requested by the user.
- Prefer small, verifiable increments. Do not claim completion without running relevant verification.

## Mandatory Technical Guardrails (summary; see PROJECT_RULES.md for full rules)
- Kotlin + Coroutines/Flow, MVVM + Clean Architecture (`data/domain/player/ui`).
- Media3 (`androidx.media3`) only; never legacy `com.google.android.exoplayer2`.
- No Google Play Services/Firebase/Play Integrity dependencies.
- No hardcoded IPTV server/DNS URL; use remote config + local cache/fallback.
- OkHttp/Retrofit + lenient kotlinx.serialization; tolerant SSL handling for IPTV cert issues; configurable User-Agent across networking and Media3.
- Streaming parse + batch Room inserts for large payloads; Paging 3 for large lists.
- Atomic sync that preserves favorites/watch history (keyed by `stream_id`).
- Player rules (when implemented): low-latency live buffer, reconnect watchdog, failover toggle, codec handling, lifecycle/release/wake-lock discipline.
- TV/mobile UX rules (when implemented): TV overscan/focus/RTL isolation and device routing.
- All UI work must follow `DESIGN.md` (tokens, states, TV/mobile interaction rules, and anti-slop rules). Do not create UI screens that diverge from `DESIGN.md` without documenting the reason in `DECISIONS.md`.

## Code Hygiene
- Keep every Kotlin file under **350 lines**.
- No placeholders, no truncated code, no `// ...` omissions.
- Keep player logic isolated to the `player` package/module boundary.
- Preserve existing user changes; do not revert unrelated files.
- Favor clear, testable code and explicit error handling over speculative abstractions.

## Documentation Rules (required)
- Update `STATE.md`, `DECISIONS.md`, and `CHANGELOG.md` at the **end of milestones** or when **explicitly requested** (not after every minor prompt).
- Updates must be grounded in actual repository state and verified commands/results (record the exact command(s) run).
- Do not mark milestones/tasks complete in docs unless verified.
- Keep `MILESTONES.md` status/scope aligned with real progress.

## Reviewer Expectations
- Reviewers must check **both**:
  1. **Code correctness** (logic, edge cases, runtime/crash risks, lifecycle/resource leaks, concurrency/state issues, security/config risks), and
  2. **Rule compliance** (`AGENTS.md` + `PROJECT_RULES.md`, scope boundaries, architecture/network/media constraints).
- Staying under line limits or passing compilation does **not** by itself guarantee logical or architectural correctness.

## Build / Test Commands
- Unit tests + debug build (default verification):  
  `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain`
- Debug build only (when tests are unchanged/not applicable):  
  `.\gradlew.bat :app:assembleDebug --console=plain`
- Targeted tests (preferred when scope is narrow):  
  `.\gradlew.bat :app:testDebugUnitTest --tests "com.streamflow.iptv.<TestClass>" --console=plain`
