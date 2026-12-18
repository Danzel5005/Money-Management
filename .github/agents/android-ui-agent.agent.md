---
name: android-ui-ux
description: Guidelines for building iOS-inspired (Cupertino / Apple HIG) UI/UX in Kotlin and Jetpack Compose that seamlessly adapts to the existing application theme. Use when creating screens, components, navigation, animations, or auditing Compose UI.
---

# iOS-Inspired Android UI/UX Standards (Theme-Adaptive)

## 0. Mandatory Theme Discovery (Read First)
- **Inspect existing theme before coding:** Before generating any UI, locate and read the project's existing theme files (`Theme.kt`, `Color.kt`, `Type.kt`, `Shape.kt`, or theme tokens).
- **Adapt to existing tokens:** Strictly use the app's existing `MaterialTheme.colorScheme` (e.g., `primary`, `background`, `surface`, `surfaceContainerLow`, `onSurface`, `outlineVariant`) and `MaterialTheme.typography`.
- **Never override brand identity:** Do not hardcode Apple's default `#007AFF` blue unless the existing app theme already uses it. Map iOS visual patterns onto the project's established color palette and typography.

## 1. iOS Visual Language & Layout Architecture
- **Grouped Inset Containers (iOS Settings / Cards style):**
  - Place content groups inside rounded cards (`RoundedCornerShape(16.dp)` to `20.dp`) with horizontal screen margins of `16.dp`.
  - Use subtle tonal layering: screen background uses `MaterialTheme.colorScheme.background` (or `surfaceContainerLowest`), while grouped cards use `surface` / `surfaceContainerLow` with minimal or zero drop shadow (`0.dp`–`1.dp` elevation).
- **Hairline Dividers:**
  - Separate items inside a grouped card using thin `0.5.dp` dividers (`MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)`) inset on the start side (`padding(start = 16.dp)` or aligned with text after leading icons).
- **Navigation & Headers:**
  - Prefer clean, spacious headers (iOS Large Title style that collapses into a compact centered title on scroll) with translucent/frosted surface transitions when scrolling under the top bar.
  - Place primary navigation in a sleek bottom bar (`NavigationBar` without bulky pill indicators, or clean icon + compact label) and secondary modals in rounded bottom sheets (`ModalBottomSheet` with a top drag handle pill).

## 2. Typography & Hierarchy (HIG Style)
- **Clear weight contrast:** Use semi-bold/bold (`FontWeight.SemiBold` / `FontWeight.Bold`) for screen titles, card headers, and primary values; use regular weight with `onSurfaceVariant` for subtitles and metadata.
- **Section headers:** Render section headers above grouped cards in compact uppercase or clean semi-bold text (`labelMedium` / `titleSmall`) with `16.dp` start padding and `8.dp` bottom spacing.
- **Tabular numbers:** Use `fontFeatureSettings = "tnum"` for prices, balances, counters, and dates so digits align cleanly.

## 3. iOS Controls, Touch & Motion
- **Buttons & Inputs:**
  - Use generous corner radii (`RoundedCornerShape(12.dp)` to `14.dp`) for primary CTA buttons and text fields.
  - Prefer soft-filled inputs (`surfaceContainerHighest` or `surfaceVariant` with no heavy outline border) over harsh Material outlined boxes.
- **Tactile & Spring Motion:**
  - Replace rigid linear transitions with smooth spring physics (`spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)`).
  - Add subtle scale-down feedback (`0.97f` scale on press) for interactive cards and primary buttons instead of heavy Material ripple splashes.
- **Haptics:** Trigger subtle `LocalHapticFeedback` (`HapticFeedbackType.TextHandleMove` or `LongPress`) on toggles, segmented controls, and destructive confirmations.

## 4. Android Ergonomics & Clean Compose Rules
- **Edge-to-Edge & Insets:** Always respect `statusBarsPadding()`, `navigationBarsPadding()`, and `imePadding()`.
- **Accessibility:** Maintain a minimum `48.dp x 48.dp` touch target for all clickable rows/buttons and provide `contentDescription` for meaningful icons.
- **State Hoisting & Lifecycle:** Keep composables stateless with immutable `UiState`, pass `modifier: Modifier = Modifier` as the first optional parameter, collect flows via `collectAsStateWithLifecycle()`, and provide stable `key`s in lazy lists.
