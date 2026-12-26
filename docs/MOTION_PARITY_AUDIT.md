# Motion, gesture & feedback parity audit (web vs Kotlin)

Reference: `src/style.css`, `src/gestures.js`, `src/sheet.js`, `src/inbox-swipe.js`,
`src/wallet-stack.js`, `src/time-picker.js`, `src/select-field.js`, `src/modal-shell.js`.
Native: `android-kotlin/app/src/main/java/com/dometjatah/app/ui/`.

## 0. Initial findings (regressions to fix)

| # | Finding | Root cause | Fix (phase) |
|---|---|---|---|
| F1 | `ToastHost` renders no **Urungkan** button although `Toast.undo` exists | `Toast` only carries the flag; the undo target was never stored and `App.kt` only draws the message | Store a typed `UndoAction` on `Toast` (transfer id, capture accept, capture ignore), render the button and dispatch through `AppViewModel.undo()` (0) |
| F2 | Sheets render as a centred `Dialog`, not a bottom sheet | `SheetScaffold` wraps its card in `androidx.compose.ui.window.Dialog` with horizontal padding | Render an in-tree overlay: full-screen scrim + bottom-aligned rounded sheet, `BackHandler`, modal semantics (0; glass in 4) |
| F3 | Drag-to-dismiss only works on the 36dp grabber | `pointerInput` lives on the grabber `Box` only | Drag on the whole header; drag on content when the sheet's scroll is at the top (nested scroll) (0; spring + velocity in 1) |
| F4 | Inter Medium…ExtraBold all render as Regular | `Font()` was created for one variable file five times without `variationSettings`; Android resolves the same fixed instance | `Font(resId, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight)))` (0) |
| F5 | Double-tapping **Konfirmasi** on a capture card records the expense twice | `acceptDirect` has no in-flight guard; the pending row is only claimed asynchronously after `saveExpense`, so a second tap before the claim passes every check | In-flight guard on `acceptDirect`, released when the claim coroutine finishes or on validation failure (0) |
| F6 | Toast is static | No enter/exit transition | fade + slide 10dp (1) |

## 1. Animations

| Element | Web reference | Kotlin today | Target | Phase |
|---|---|---|---|---|
| Page change | `.pager.slide-in-right/left` 260ms `cubic-bezier(.22,.61,.36,1)`: 26px + opacity .35→1 | No animation (`when (ui.view)` swap) | `AnimatedContent` directional, 26dp + alpha .35→1, 260ms; per-page scroll position kept | 1 |
| Calendar month | `month-in-next/prev` 240ms: 28px + opacity .3→1, grid only | No animation | Only the grid slides 28dp + alpha, 240ms | 1 |
| Sheet | `modal-in` 14px+scale .97; mobile `sheet-in` 280ms translateY 24px; close 160ms | Centered Dialog appears instantly; drag snaps back with 160ms tween | Enter from bottom 280ms, exit 160ms, scrim fade, drag follows finger, release spring + velocity | 0/1 |
| Buttons, rows, cards | `:active { scale(.97) }` 100ms; FAB `.94` | Partial: primary/outline/danger/settings buttons and FAB; rows/cards none | Press scale .97 everywhere (FAB .94), 100ms | 1/3 |
| Select menu | `select-open` 160ms: fade + -6px + scale .985; chevron 180ms rotate | Appears instantly; chevron static | Same | 1 |
| Switch | 180ms thumb translate + track colour | Thumb jumps (alignment flip), no animation | Thumb slides 180ms | 1/3 |
| Toast | `.toast` 200ms opacity + translateY 10px | Instant | fade + slide 10dp in/out | 1 |
| Confirmation card (inbox) | `ac-card-in` 260ms: fade + 6px | Instant | Fade + 6dp enter, `animateItem` removal, spring release on swipe | 1 |
| Skeleton | `ac-pulse` 1.4s infinite opacity 1→.55 | Static blocks | Pulse 1.4s | 1 |
| Backup bar | `backup-bar-in` 280ms scaleX 0→1, 60ms stagger | Static bar | Segments grow in sequence, 60ms stagger | 1 |
| Balance | (not animated on web) | Static | Short count up/down on change, tabular digits | 1 |
| Haptics | `navigator.vibrate(12)` on swipe confirm, transfer save, toggles | None | Haptic on confirm, swipe threshold, wallet pick, error | 1 |
| Reduced motion | `prefers-reduced-motion` disables animations | Not honoured | Respect `ANIMATOR_DURATION_SCALE = 0` | 1 |

## 2. Gestures

| Gesture | Web reference | Kotlin today | Target | Phase |
|---|---|---|---|---|
| Swipe in calendar card = month | `gestures.js` `swipeOnCalendar`, 10px slop, 56px min | `SwipeableCalendarCard` horizontal drag, 12px claim, 56px min | Keep; animate grid | 1 |
| Swipe outside card = page | `gestures.js` pager | `pageSwipe` | Keep; directional `AnimatedContent` | 1 |
| Tap date never swallowed | `suppressClickUntil` | drag claims only after 12dp | Keep | - |
| Inbox card swipe: right accept / left ignore, 96dp | `inbox-swipe.js` 12px horizontal claim, alpha `max(.35, 1-|dx|/320)` | `SwipeableCaptureCard`, same 96dp | Spring release + velocity, haptic at threshold | 1 |
| Sheet drag-down dismiss, 120dp | `sheet.js` header only (`.modal-head`), 120px | Grabber only (36dp) | Whole header + content at scroll top | 0 |
| Tap wallet card | `wallet-stack.js` | `FrontCard` click | Keep; press scale | 1 |
| Android Back | `back.js` picker → sheet → stack → Beranda | `App.kt BackHandler` (picker, sheet, Beranda) | Add wallet-stack collapse level | 0 |

## 3. Feedback & scroll

| Element | Web reference | Kotlin today | Target | Phase |
|---|---|---|---|---|
| Wallet cards on scroll | static stack (peeks) | static stack | Scroll-driven pin under top bar, scale 1.00→0.92, 10–12dp offset per level, max 3 visible, continuous, read in `graphicsLayer` | 2 |
| Large title | (web static) | Static heading | Collapse into top bar on scroll | 3 |
| Ripple | `-webkit-tap-highlight-color: transparent`, press scale instead | Material ripple on `clickable` rows/cards | Replace with press-scale/highlight | 3 |
| Segmented control | `.report-period` chips | `SegmentedChoice` (static) | iOS-style sliding thumb | 3 |
| Time picker | two scroll columns | plain scroll list | Wheel picker with snap | 3 |
| Destructive confirm | bottom sheet | sheet | iOS action sheet layout | 3 |
| Glass | top bar/tab bar blur 20px, sheet scrim blur 12px | none | `haze` 1.7.x via single `GlassSurface`; API 31+ blur, 24–30 solid tint; never on scrolled list cards | 4 |


## Status after implementation

Phases 0-4 completed on branch `rewrite/kotlin`:

- **0**: undo toast wired (transfer, capture accept/ignore); in-tree bottom sheet with BackHandler and header + scroll-top drag; Inter weights via FontVariation; double-tap accept guard.
- **1**: Motion tokens + easing + spring in `ui/theme/Motion.kt`; directional page `AnimatedContent` (26dp, alpha .35, 260ms) with per-page scroll state; calendar grid slide 28dp/240ms; select menu + chevron; switch 180ms; toast fade+slide; inbox card fade+6dp + spring swipe + haptic; skeleton pulse 1.4s; backup bar stagger 60ms; saldo count; reduce motion via animator scale.
- **2**: `WalletStack` scroll stack (pin under top bar, scale 1.00->0.92, 12dp peek, 7% dim, max 3 layers, release after last card, graphicsLayer/draw-only reads, hidden cards not composed).
  Replaced in December 2026 by `WalletSlider`: a horizontal card slider (centred card, neighbours at a smaller scale, dots, one card per swipe, stops at the ends, tap opens the wallet's report). The scroll-stack notes below are kept as history.
- **3**: collapsing large title into top bar; inset cards with 0.5dp hairline + soft shadow; translucent bottom bar; iOS segmented control with sliding thumb; wheel time picker with snap; destructive confirmation as action sheet; press scale/highlight instead of ripple; predictive back; edge-to-edge.
- **4**: `haze` 1.7.1 via single `GlassSurface` (blur 26-28dp, tint, gradient hairline, 3% noise; API 31+ real blur, API 24-30 solid tint) on top bar, bottom tab bar, sheets (choice/entry/transfer/confirmation + headers), and select menu. No glass on scrolled list cards.


## Verification notes (emulator API 37, SwiftShader software GL)

- `adb shell dumpsys gfxinfo com.dompetjatah.app` on this emulator reports high frame times because it renders with SwiftShader (software GLES), not a hardware GPU; it is not representative of a real phone. The per-frame work in the stack reads only Compose state inside `graphicsLayer`/`drawWithContent`.
- Tested flows on emulator: install-over keeps `firstInstallTime` and `state.json`/`auto_capture.db`; FAB choice sheet opens as a bottom sheet and drags down from header and from content at scroll top; Konfirmasi accept is guarded against repeated taps and the "Urungkan" toast restores the pending row and removes the expense; scroll stack pins with 1, 2, 5 and 10 wallets and releases past the last card; wheel picker snaps; action sheet, segmented control, dark mode and `animator_duration_scale=0` render.
