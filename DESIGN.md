# DESIGN.md — StreamFlowTV

## Purpose
This document is the **implementation-ready visual and interaction contract** for all StreamFlowTV UI work (Milestone 3+). It ensures Android TV (D-Pad/Leanback) and Android Mobile (touch/Material 3) share one cohesive, premium **dark-cinema** identity while remaining cleanly adaptable to future desktop/large-screen surfaces.

**Rule:** All UI code must follow this document. If a screen needs to deviate, document the reason in `DECISIONS.md` before implementation.

---

## 1. Visual Identity & Color Tokens

### 1.1 Design direction
- **Mood:** calm, premium, cinematic, low-glare. Content (posters/channel art/video) is the hero.
- **Contrast:** high legibility from couch distance (TV) and bright indoor mobile use, without pure-white glare.
- **Surfaces:** deep layered dark surfaces with subtle elevation/border separation (no flat gray soup, no neon gradients).
- **Accent usage:** restrained. Accent highlights focus/selection/primary actions; it must not recolor whole screens.

### 1.2 Core palette (dark-cinema)

| Token | Hex | Usage |
|---|---:|---|
| `color.bg.canvas` | `#0B0F14` | App/root background, deepest layer behind video and page content. |
| `color.bg.surface` | `#121821` | Primary cards, list rows, panels, sheets. |
| `color.bg.surfaceElevated` | `#18212C` | Raised/hovered/focused container base, dialogs, player overlays. |
| `color.bg.surfaceMuted` | `#0F151D` | Secondary containers, input backgrounds, inactive rails. |
| `color.bg.overlayScrim` | `#B3000000` | Video/player overlays and modal scrims (70% black). |
| `color.border.subtle` | `#2A3441` | Default card/panel borders and dividers. |
| `color.border.strong` | `#3A4758` | Emphasized boundaries, selected containers, split panes. |
| `color.text.primary` | `#F3F6FA` | Primary text, titles, selected labels. |
| `color.text.secondary` | `#B7C3D1` | Metadata, subtitles, helper text. |
| `color.text.muted` | `#7F8C9A` | Disabled/tertiary hints, timestamps when inactive. |
| `color.text.inverse` | `#0B0F14` | Text on bright accent/semantic fills. |
| `color.accent.primary` | `#4CC9F0` | Primary brand accent: focused border/glow, active player controls, primary CTA, progress. |
| `color.accent.primaryContainer` | `#143746` | Selected/focused container tint, active tab/segment background. |
| `color.accent.secondary` | `#7C8CFF` | Secondary accent: secondary actions, badges, highlights, info accents (used sparingly). |
| `color.accent.secondaryContainer` | `#232A4A` | Secondary selected container tint. |
| `color.focus.ring` | `#8BE3FF` | TV focus ring / high-visibility outline (must pass contrast on dark surfaces). |
| `color.focus.glow` | `#334CC9F0` | Optional soft focus halo (20% alpha). Never the only focus indicator. |

### 1.3 Semantic status colors

| Token | Hex | Usage | Non-color companion |
|---|---:|---|---|
| `color.status.live` / online | `#3DDC97` | Live/online/healthy/success. | "LIVE" label or dot + text. |
| `color.status.liveContainer` | `#123427` | Live badge background. | Badge shape/label. |
| `color.status.buffering` / warning | `#F4C95D` | Buffering, reconnecting, degraded, expiring-soon. | Spinner/progress + text ("Buffering…"). |
| `color.status.bufferingContainer` | `#3A3118` | Warning/buffering container. | Icon + text. |
| `color.status.error` / offline | `#FF6B6B` | Error, offline, auth failed, playback failed. | Error icon + message + action. |
| `color.status.errorContainer` | `#3A1D22` | Error container/banner background. | Icon + text + retry CTA. |
| `color.status.neutral` | `#8A98A8` | Unknown/off-air/idle metadata. | Explicit label. |

### 1.4 Color rules
- Minimum text contrast target: **WCAG AA** for normal text on surfaces (prefer 4.5:1+). TV focus indicators must be visible at 3m.
- Do **not** use color as the only state signal. Pair with icon, label, shape, border, scale, or layout change.
- Disabled state: keep text readable (`#98A4B2` on dark) and reduce container opacity/border emphasis; do not hide meaning.
- Over imagery/video thumbnails use scrims (`color.bg.overlayScrim` / gradient) before placing text.
- Keep player controls/seekbar/timestamps legible on bright video frames (scrim + strong text/icon colors).

### 1.5 Compose token mapping (implementation note)
- Map tokens to Material 3 `ColorScheme` / TV Material theme equivalents during Milestone 3.
- Keep token names in code as a single source (`ui/theme/DesignTokens.kt` or theme equivalents) to avoid per-screen hex literals.
- Same semantic tokens are shared by TV and Mobile; density/shape may vary by component variant, not by ad-hoc colors.

---

## 2. Typography, Spacing & Shape Scale

### 2.1 Typography hierarchy
Use platform sans-serif (Roboto/Compose default) with clear weight/size separation. TV sizes are larger for 10-foot readability; mobile uses the same hierarchy with smaller defaults.

| Token | TV (sp) | Mobile (sp) | Weight | Use |
|---|---:|---:|---:|---|
| `type.display` | 44 | 34 | SemiBold | Hero title / featured channel or VOD title. |
| `type.headline` | 32 | 28 | SemiBold | Screen titles. |
| `type.title` | 24 | 20 | SemiBold | Section headers, dialog titles. |
| `type.bodyLg` | 20 | 16 | Medium/Normal | Primary row text, button labels on TV. |
| `type.body` | 18 | 14/16 | Normal | Standard body/metadata. |
| `type.label` | 16 | 12/14 | Medium | Badges, chips, metadata labels. |
| `type.caption` | 14 | 12 | Normal | Secondary hints, EPG time, helper text. |

Rules:
- Max 2 font weights per component (usually Normal/Medium or Medium/SemiBold).
- Use `FontFeature`/tabular numerals for timestamps/durations where available.
- Truncate long mixed-language titles with ellipsis; do not shrink below readable minimums.

### 2.2 Spacing scale (fixed)
Only use these spacing tokens for layout rhythm (exceptions require comment in code review):

| Token | Value | Typical use |
|---|---:|---|
| `space.1` | `4dp` | Icon/text tight gap, micro padding. |
| `space.2` | `8dp` | Small internal padding, chip spacing. |
| `space.3` | `12dp` | Compact row padding, metadata gaps. |
| `space.4` | `16dp` | Default content padding, list item padding. |
| `space.5` | `24dp` | Section spacing, TV minimum vertical safe margin. |
| `space.6` | `32dp` | Large section spacing, desktop/tablet outer gutters. |

Additional layout constants:
- `layout.tv.safe.vertical = 24dp` (minimum)
- `layout.tv.safe.horizontal = 48dp` (minimum)
- `layout.mobile.gutter = 16dp` (default), `24dp` on wide screens
- `layout.desktop.gutter = 32dp` (future)

### 2.3 Corner radius tokens

| Token | Value | Use |
|---|---:|---|
| `radius.xs` | `6dp` | Small badges/chips. |
| `radius.sm` | `10dp` | Buttons, inputs, small cards. |
| `radius.md` | `14dp` | Standard cards, list containers. |
| `radius.lg` | `20dp` | Hero cards, dialogs/sheets. |
| `radius.pill` | `999dp` | Status pills, live badge. |

### 2.4 Card / list density rules
- **TV channel row (comfortable):** min height `72dp`; horizontal padding `16dp`; vertical padding `12dp`; icon/logo `48dp`; gap `12dp`.
- **TV category/rail item:** min height `56dp`; clear focus bounds; text left/start, count/end.
- **Mobile list row:** min height `64dp` (touch target >= `48dp`); horizontal padding `16dp`; vertical `12dp`.
- **Cards:** image/content first, metadata second, actions last. Avoid dense multi-column text blocks.
- **Lists:** prefer single primary line + one secondary metadata line. Use badges for status (LIVE/HD/ERROR) instead of extra paragraphs.
- **Empty/loading/error panels:** centered or inline with icon/illustration placeholder, title, one-line explanation, one primary action.

---

## 3. Interaction & Device Rules (TV vs Mobile + Future Desktop Readiness)

### 3.1 Android TV (D-Pad / Leanback)

#### Overscan safe zones (mandatory)
- Root TV screens must keep content inside minimum safe margins: **`24.dp` vertical, `48.dp` horizontal**.
- Full-bleed video/background may extend edge-to-edge; interactive/content overlays must respect safe zones.
- Player controls, channel lists, settings, dialogs, and toasts/snackbars must not touch screen edges.

#### Focus indicators (mandatory, unmistakable at 3m)
Every focusable TV element must have a visible focused state using **at least two** of:
- 2dp-3dp `color.focus.ring` border/outline outside or inset consistently per component.
- Scale increase (`1.03` for rows, up to `1.06` for cards; never cause layout jump/clip).
- Elevated container/background shift (`color.bg.surface` -> `color.bg.surfaceElevated`/accent container).
- Subtle glow/shadow (`color.focus.glow`) as enhancement only.

Focus rules:
- Focused item is always clearly distinguishable from selected and default.
- No color-only focus. Focus must remain visible on dark and image backgrounds.
- Focus movement must be predictable (no trap loops, no unexpected jumps).
- Scrolling lists keep focused item visible with comfortable padding.

#### Focus traversal and initial focus
- Define explicit focus order per screen: top nav/rail -> content list/grid -> detail/action pane -> player controls.
- Each screen sets an **initial `FocusRequester` target** on first composition:
  - Home/Channels: first category or first channel row (whichever is primary).
  - Player: Play/Pause control (or primary error retry action when in error state).
  - Dialogs: primary safe action (Cancel/Close) unless destructive confirmation requires explicit choice.
  - Search: search field.
- Restore focus to the last focused item when returning from detail/player/dialog where possible.
- Handle D-Pad LEFT/RIGHT/UP/DOWN explicitly for rails, grids, and player transport controls.

### 3.2 Mobile (Touch / Material 3)
- Touch targets >= **48dp x 48dp** (prefer 56dp for primary bottom/player actions).
- Thumb-friendly primary actions near reachable zones; avoid critical actions only at top corners.
- Same information architecture and ViewModels/state as TV; only layout/presentation adapts.
- Use adaptive layouts:
  - Compact width: single-pane list/detail navigation.
  - Medium/expanded width: two-pane (categories/list + detail/player) when practical.
  - Future desktop: multi-pane with persistent side rail, pointer/keyboard focus support, and same state models.
- Support touch gestures only as enhancements; core actions must have visible controls.

### 3.3 Shared state and future desktop readiness
- **One UI state model per feature** in ViewModel/domain UI state; TV/Mobile/Desktop renderers consume it.
- No player/business logic in Composables. Player controls call ViewModel/use-case intents.
- Components should accept modifier/size constraints and avoid hardcoded screen widths.
- Use responsive breakpoints/window size classes (Compact/Medium/Expanded) for layout switching.
- Keep navigation/state restoration deterministic for keyboard, D-Pad, touch, and pointer.

### 3.4 Localization & media isolation
- Support Arabic **RTL** app layout with clean mixed Arabic/English titles (no broken punctuation/order in UI labels).
- Use `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl)` at screen/app scope as needed; do not hardcode LTR for the whole app.
- **Strict LTR isolation** for media playback surfaces regardless of app locale:
  - Video surface/container (`PlayerView`/Compose wrapper) = `LayoutDirection.Ltr`.
  - Seek/progress bar, scrubber, trickplay position = `LayoutDirection.Ltr`.
  - Timecodes/duration (`00:00 / 01:23:45`, live edge labels) = `LayoutDirection.Ltr`.
  - Buffer/loading overlay over video keeps controls LTR but error text can follow localized layout inside a localized panel.
- For mixed Arabic/English channel titles, render text with proper direction handling (layout direction from locale + bidi-safe text rendering; avoid manual string reversal).

---

## 4. Complete State Coverage & Anti-Slop Rules

### 4.1 Required UI states
Every interactive/listable/media component must define visuals for these states (when applicable):

| State | Visual behavior | Required content/behavior |
|---|---|---|
| `Default` | Surface `color.bg.surface`, subtle border `color.border.subtle`, primary/secondary text hierarchy. | Clear label/metadata; no decorative noise. |
| `Focused` (TV/keyboard) | Strong visible ring (`color.focus.ring`), elevated background, slight scale (rows/cards), icon/text contrast preserved. | Focus is obvious at 3m; no layout jump. |
| `Selected` | Accent-tinted container (`primaryContainer`/secondaryContainer), strong border or indicator bar, selected icon/check where relevant. | Selection is distinct from focus (can combine: selected + focused). |
| `Pressed` (mobile/pointer) | Brief darken/overlay or ripple within component bounds; no color flash. | Immediate feedback < 100ms perceived. |
| `Disabled` | Muted container/border, readable muted text, no focus/press accent. | Explain why when possible (e.g., "No EPG"). |
| `Loading` | Skeleton/shimmer blocks using `surfaceMuted`/`surfaceElevated` pulse; no spinner-only full pages for lists. | Preserve layout shape to avoid jank; show cancel/retry if long. |
| `Empty` | Calm empty panel/illustration icon, title, one-line guidance, primary action. | Example: "No channels found" + "Refresh". |
| `Error/Offline` | Error container/border/icon, clear human message, retry/back action; offline uses same pattern with offline icon/label. | Never show raw stack traces; keep last good data visible when safe. |
| `Buffering/Degraded` (media) | Visible buffering indicator + status text; keep controls accessible. | Distinguish buffering vs offline vs fatal error. |

### 4.2 Component-specific state notes
- **Channel/category row:** default, focused, selected-currently-playing, loading skeleton, empty category, sync error.
- **Player controls:** default, focused, pressed, disabled (e.g., no next channel), loading/buffering, reconnecting, fatal error with retry.
- **Live badge:** LIVE (green), buffering/reconnecting (amber), offline/error (red), unknown (neutral) — always includes text.
- **Images/posters/logos:** loading placeholder, missing-image fallback (monogram/icon), error fallback; no broken-image icon.

### 4.3 Anti-slop rules (explicitly forbidden)
- **Forbidden:** color-only restyling for focus/selection/error/success. Every state must also change shape/border/icon/text/layout/elevation.
- **Forbidden:** generic unstyled boilerplate cards/lists with default Material padding and no hierarchy.
- **Forbidden:** random spacing/radius values outside the token scale.
- **Forbidden:** pure black/white extremes for large surfaces (`#000000`/`#FFFFFF`) except video black and tiny icons when needed.
- **Forbidden:** more than one primary accent action per screen area.
- **Forbidden:** spinner-only screens for catalog loads when skeleton layout is possible.
- **Forbidden:** raw exception strings, placeholder lorem ipsum, or dead-end empty states with no action.
- **Forbidden:** player seekbar/timestamps following RTL direction.
- **Required:** consistent iconography stroke/fill style, consistent alignment, visible labels for critical actions on TV.

### 4.4 Implementation checklist (Milestone 3 PR gate)
- [ ] Uses `DESIGN.md` tokens (no ad-hoc screen colors/sizes/radii).
- [ ] TV safe zones `24dp` vertical / `48dp` horizontal respected.
- [ ] TV initial `FocusRequester` set and D-Pad traversal verified.
- [ ] Focus/selected/loading/empty/error states implemented (not color-only).
- [ ] Shared ViewModel/state used by TV and Mobile variants.
- [ ] Player surface/seekbar/timestamps forced to `LayoutDirection.Ltr`.
- [ ] Arabic/RTL layout checked with mixed Arabic/English text.
- [ ] Touch targets >= 48dp on mobile. 

### 4.5 Accessibility & performance notes
- Provide content descriptions for icon-only controls (play/pause, retry, back, favorite).
- Keep animations subtle (150-250ms) and avoid motion that obscures focus.
- Skeleton shimmer must be low-contrast and optional to disable later for accessibility/perf.
- Do not use expensive blur/backdrop effects on low-end TV boxes; prefer translucent scrims.