# RElens — Design System

> AI-Powered Wearable Memory Assistance System
> Milestone 1 — Task 1.0 (Reusable UI Component Library) & Task 1.1 (Patient Dashboard)

The design system is the single source of truth for SmritiLens UI. It provides
tokens (`core/ui/theme`) and reusable, stateless composables
(`core/ui/components`), all built on Material 3 with dark-mode, dynamic color,
and accessibility built in.

Design principles:

1. **Material 3.** All components wrap `androidx.compose.material3` primitives.
2. **Theme-aware.** Components resolve colors from `MaterialTheme.colorScheme`
   at call time, so they automatically adapt to light, dark, and dynamic
   color.
3. **Accessible by default.** Every interactive element guarantees a ≥ 48dp
   touch target; text uses a large, readable type scale and inherits system
   font scaling.
4. **Stateless.** Components are pure functions of their parameters. No
   component owns state or business logic.
5. **No icons dependency.** The library uses typography and color only — it
   does not depend on `material-icons`, keeping the dependency graph minimal.

## Design Tokens (`core/ui/theme`)

### Spacing

4dp grid. Use these instead of raw `dp` values.

| Token     | Value  |
| --------- | ------ |
| `Spacing.XS` | 4.dp |
| `Spacing.SM` | 8.dp |
| `Spacing.MD` | 16.dp |
| `Spacing.LG` | 24.dp |
| `Spacing.XL` | 32.dp |
| `Spacing.XXL` | 48.dp |

### Dimensions

| Token                    | Value    | Usage                          |
| ------------------------ | -------- | ------------------------------ |
| `Dimensions.QuickActionMinHeight` | 64.dp | Quick action targets     |
| `Dimensions.LoadingIndicatorSize` | 48.dp | Progress indicator       |
| `Dimensions.EmergencyButtonHeight` | 64.dp | Emergency button height |
| `Dimensions.ProfileAvatarSize`    | 72.dp | Person profile placeholder |
| `Dimensions.IllustrationPlaceholderSize` | 200.dp | Face registration angle illustration |
| `Dimensions.ThumbnailSize`        | 72.dp | Preview thumbnails |
| `Dimensions.ProgressIndicatorHeight` | 8.dp | Segmented progress segments |
| `Dimensions.CardContentPadding`   | 16.dp | Standard card inset      |
| `Dimensions.MaxContentWidth`      | 560.dp | Content width cap        |
| `Dimensions.DialogMaxWidth`       | 400.dp | Dialog width cap         |

### Elevations

| Token            | Value  |
| ---------------- | ------ |
| `Elevations.None`      | 0.dp |
| `Elevations.Card`      | 2.dp |
| `Elevations.Elevated`  | 4.dp |
| `Elevations.Dialog`    | 6.dp |
| `Elevations.Floating`  | 8.dp |

### Corner Radius

| Token                 | Value  |
| --------------------- | ------ |
| `CornerRadius.Small`      | 8.dp |
| `CornerRadius.Medium`     | 12.dp |
| `CornerRadius.Large`      | 16.dp |
| `CornerRadius.ExtraLarge` | 24.dp |

Cards use `CornerRadius.Large`; badges and tags use `CornerRadius.Small`.
Buttons keep Material 3's default fully-rounded shape.

### Animation Durations

| Token                    | Value |
| ------------------------ | ----- |
| `AnimationDurations.FastMs`  | 150 ms |
| `AnimationDurations.MediumMs`| 300 ms |
| `AnimationDurations.SlowMs`  | 600 ms |

### Accessibility

| Token                        | Value  |
| ---------------------------- | ------ |
| `Accessibility.MinTouchTargetSize` | 48.dp |

Every interactive component enforces this minimum target size via
`Modifier.defaultMinSize(minHeight = Accessibility.MinTouchTargetSize)`.

### Typography Scale (`Type.kt`)

Full Material 3 type scale, tuned for readability:

| Style            | Size | Line height | Weight  |
| ---------------- | ---- | ----------- | ------- |
| `displayLarge`   | 57sp | 64sp        | Normal  |
| `headlineLarge`  | 32sp | 40sp        | Normal  |
| `headlineMedium` | 28sp | 36sp        | Medium  |
| `titleLarge`     | 22sp | 28sp        | Normal  |
| `titleMedium`    | 16sp | 24sp        | Medium  |
| `titleSmall`     | 14sp | 20sp        | Medium  |
| `bodyLarge`      | 16sp | 24sp        | Normal  |
| `bodyMedium`     | 14sp | 20sp        | Normal  |
| `bodySmall`      | 12sp | 16sp        | Normal  |
| `labelLarge`     | 14sp | 20sp        | Medium  |
| `labelMedium`    | 12sp | 16sp        | Medium  |
| `labelSmall`     | 11sp | 16sp        | Medium  |

### Typography Extensions (`TypographyExtensions.kt`)

App-specific styles derived from the scale. All are extensions on `Typography`
(`MaterialTheme.typography`):

| Extension          | Based on      | Used by                |
| ------------------ | ------------- | ---------------------- |
| `clockDisplay()`   | `displayLarge` 64sp light | `LargeClock`, `OrientationCard` |
| `clockLabel()`     | `labelLarge` spaced 2sp   | `LargeClock`     |
| `sectionHeaderTitle()` | `titleLarge` SemiBold | `SectionHeader` |
| `greetingText()`   | `headlineMedium` SemiBold | Home greeting |
| `cardTitle()`      | `titleMedium` SemiBold | Cards, `QuickActionButton` |
| `cardBody()`       | `bodyMedium` 22sp line   | Card descriptions |
| `statusLabel()`    | `labelMedium` SemiBold | `ReminderCard` badge |

## Color Usage

Components read colors from `MaterialTheme.colorScheme`, which the theme
derives from dynamic color (Android 12+) or the light/dark palettes in
`Color.kt`. Semantic color roles used across the library:

| Role          | Usage                                   |
| ------------- | --------------------------------------- |
| `primary` / `onPrimary` | Primary actions, clock display   |
| `primaryContainer` / `onPrimaryContainer` | Quick actions |
| `secondaryContainer` / `onSecondaryContainer` | Keyword tags, completed badges |
| `tertiaryContainer` / `onTertiaryContainer` | Active capture-angle card, positive memory |
| `error` / `onError` | Destructive actions (`DangerButton`, `EmergencyButton`) |
| `errorContainer` / `onErrorContainer` | Cancelled status badge |
| `surfaceContainerLow` | Standard cards, temporal orientation card |
| `surfaceContainerHigh` | Info cards, inactive capture-angle card, dialog |
| `surfaceContainerHighest` | Dismissed status badge |
| `onSurface` | Primary text |
| `onSurfaceVariant` | Secondary text, descriptions |

Rule: never hardcode a hex color in a component — always resolve through
`MaterialTheme.colorScheme`.

## Component Library (`core/ui/components`)

### Buttons

```kotlin
PrimaryButton(text = "Save", onClick = { /* ... */ })
SecondaryButton(text = "Cancel", onClick = { /* ... */ })
DangerButton(text = "Delete", onClick = { /* ... */ })
QuickActionButton(title = "Camera", subtitle = "Recognize a face", onClick = { /* ... */ })
EmergencyButton(text = "Emergency", onClick = { /* ... */ })
```

- `PrimaryButton` — filled `Button` (primary).
- `SecondaryButton` — outlined `Button`.
- `DangerButton` — filled `Button` in `error`/`onError`.
- `QuickActionButton` — full-width elevated card (≥ 64dp) in
  `primaryContainer`, the large-target shortcut for the app's main actions
  (used for the Home dashboard).
- `EmergencyButton` — full-width, 64dp-tall filled `Button` in `error`/`onError`
  for the always-visible emergency action at the bottom of the dashboard.
- All buttons accept `text`, `onClick`, optional `modifier`, and `enabled`,
  and guarantee a ≥ 48dp touch target.

### Cards

```kotlin
InfoCard(title = "Reminder", description = "Next check at 8:00 AM")
ReminderCard(title = "Morning medication", timeText = "8:00 AM", status = ReminderStatus.ACTIVE)
MemoryCard(title = "Garden walk", summary = "A quiet walk in the garden.", dateText = "Today",
           keywords = listOf("garden", "walk"))
OrientationCard(dayText = "Wednesday", dateText = "August 5", timeText = "10:24 AM")
CaptureAngleCard(title = "Front", description = "Face the camera.", isActive = true)
PositiveMemoryCard(text = "You spoke with Sarah yesterday.")
```

- `InfoCard` — neutral informational container.
- `ReminderCard` — reminder with a status badge mapped from
  `core/model/ReminderStatus` (`Active`, `Completed`, `Dismissed`, `Cancelled`).
- `MemoryCard` — title, date, summary, and wrapping keyword tags.
- `OrientationCard` — temporal orientation for the dashboard: current day,
  date, and time centered on a `surfaceContainerLow` card with the 64sp
  `clockDisplay()` time. Stateless — the caller updates `dayText`/`dateText`/
  `timeText` (e.g. from a `HomeViewModel` clock loop).
- `CaptureAngleCard` — capture-angle guidance (was `OrientationCard` in
  Task 1.0); highlights (`tertiaryContainer`) when `isActive`.
- `PositiveMemoryCard` — a `tertiaryContainer` card showing a single
  affirmative memory line ("You spoke with Sarah yesterday.").

### Display

```kotlin
SectionHeader(title = "Memory", subtitle = "Stored memories")
LargeClock(timeText = "10:24", label = "Good morning")
```

- `SectionHeader` — page/section title with optional subtitle.
- `LargeClock` — the always-on time display (64sp) with an optional caption.

### Feedback

```kotlin
LoadingIndicator(label = "Processing")
EmptyState(title = "Nothing here yet", description = "New memories appear here.")
```

- `LoadingIndicator` — centered indeterminate progress with optional label.
- `EmptyState` — centered empty-content message.

### Dialog

```kotlin
if (showDialog) {
    ConfirmationDialog(
        title = "Delete this memory?",
        message = "This action cannot be undone.",
        confirmText = "Delete",
        dismissText = "Keep",
        onConfirm = { showDialog = false },
        onDismiss = { showDialog = false }
    )
}
```

- `ConfirmationDialog` — `AlertDialog` wrapper for destructive/important
  confirmations. The caller owns visibility state.

## Accessibility Rules

1. Every tappable element is at least 48 × 48dp.
2. All text styles use `sp` and scale with the system font size.
3. Body text never drops below 14sp (`bodyMedium`); large clock text is 64sp
   and the dashboard greeting is 28sp (`headlineMedium`).
4. Color is never the only signal: status is also conveyed by text labels
   (badges), and orientation by title text.
5. Interactive cards expose click semantics through the Material `Card`
   `onClick` overload.
6. Contrast is guaranteed by pairing container roles with their matching
   `on*` content roles from the same color scheme.

## Patient Dashboard (`feature/home`)

Since Task 1.1, `feature/home/HomeScreen` is the patient dashboard rather than
a component showcase. It composes the library with sample data only:

- time-based greeting (`greetingText()`)
- temporal `OrientationCard` (day, date, time — refreshed every minute by
  `HomeViewModel`'s clock loop)
- `PositiveMemoryCard` (placeholder affirmative memory)
- `ReminderCard` for the next reminder (placeholder)
- four `QuickActionButton`s: Who Is This?, Start Conversation, Search Memory,
  Emergency
- Today's Memories section (`EmptyState` fallback or `MemoryCard`s)
- an always-visible bottom `EmergencyButton`

It contains no business logic, no fake patient identity data, and no
repository/Room/AI access. Sample content lives in `HomeViewModel`'s companion.

## Usage Rules

- Components must remain stateless. Add a `@Composable`/`remember` wrapper in
  the calling feature if state is needed.
- Prefer tokens over raw `dp`/`sp`.
- Do not introduce new dependencies for UI work; use Material 3 primitives and
  typography only.
- New components belong in `core/ui/components`; new tokens in `core/ui/theme`.

## Verification

| Check                                        | Result |
| -------------------------------------------- | ------ |
| `./gradlew :app:assembleDebug`               | PASS   |
| `./gradlew :app:testDebugUnitTest`           | PASS   |
| `./gradlew :app:compileDebugAndroidTestKotlin` | PASS |
| `./gradlew :app:lintDebug`                   | PASS (0 errors; 19 pre-existing informational warnings only) |
| No TODO / FIXME comments                     | PASS   |
| No dependency changes                        | PASS   |
