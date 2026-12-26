# Parity ledger

Every screen, sheet, state, gesture and action of the Capacitor build, where it
lives in the reference code, and where the Kotlin build implements it.

Status legend: **✔** implemented and verified on a device/emulator, **◑**
implemented, verified by unit test only, **-** not applicable on Android.

The reference is `src/` (branch `feature/premium-ui`, baseline `ebc9237`); the
native build is `android-kotlin/`.

## Shell

| Element | Reference | Kotlin | Status |
|---|---|---|---|
| Top bar: brand, "dompetjatah", date, settings icon | `shell.js` `render()` | `App.kt` `TopBar` | ✔ |
| Date format "Kamis, 17 Desember" | `dateLabel(ui.today, {weekday,day,month})` | `Dates.weekdayDayMonth` | ✔ |
| Bottom navigation, four items | `shell.js` `navItems("bottom")` | `components/Navigation.kt` `BottomNav` | ✔ |
| Nav badge with pending count (`99+` cap) | `shell.js` `navItems` | `BottomNav` | ◑ |
| Add FAB, 51 dp, 15 dp radius | `shell.js` `.fab` | `AddFab` | ✔ |
| Toast, 2.8 s | `dom.js` `showToast` | `App.kt` `ToastHost` | ✔ |
| Toast with "Urungkan" (5 s) | `dom.js` `showToast({undo})` | `ToastHost` + `UndoAction` | ✔ |
| Page transition slide (left/right by index) | `navigation.js` `setView` | `AppViewModel.setView` | ✔ |
| Swipe left/right between pages | `gestures.js` | `components/PagePager.kt` | ✔ |
| Sidebar (≥761 dp landscape) | `shell.js` `.sidebar` | `components/Sidebar.kt`, `AppLayout` | ✔ |

> Landscape follows the web breakpoints: sidebar (250 ↔ 76 dp, swipe) from 761 dp,
> compact bottom bar below that.

## Beranda

| Element | Reference | Kotlin | Status |
|---|---|---|---|
| Eyebrow "RINGKASAN DOMPET" | `views.js` `renderHome` | `HomeScreen` | ✔ |
| Greeting header + footer, defaults | `store.js` `greetingText` | `Greeting.headerOr/footerOr` | ✔ |
| Pencil opens "Teks sambutan" | `data-action="edit-greeting"` | `Sheet.GreetingEdit` | ✔ |
| "Atur dompet" heading action | `data-action="settings"` | `HomeScreen` → `openSettings` | ✔ |
| Over-budget alert, one line per wallet | `views.js` `overBudgetWarning` | `OverBudgetAlert` | ◑ |
| Balance card: total saldo, coverage, wallets, expected date, progress | `views.js` `.balance-card` | `BalanceCard` | ✔ |
| Wallet stack (collapsed, peeks, fan, pick) | `ui.js` `walletStack` | `components/WalletStack.kt` | ✔ |
| Wallet card totals + "Cukup N hari · sisa jatah" | `ui.js` `walletFootText` | `FrontCard`/`FanCard` | ✔ |
| Recent expenses (4) + "Lihat semua" | `views.js` | `RecentCard` | ✔ |
| Recent income (4) + "Lihat semua" | `views.js` | `RecentCard` | ✔ |
| Empty states with first-record action | `views.js` `empty-inline` | `EmptyInline` | ✔ |

## Kalender

| Element | Reference | Kotlin | Status |
|---|---|---|---|
| Month heading + prev/next | `views.js` `renderCalendar` | `CalendarScreen` | ✔ |
| Weekday row "Min…Sab" | `views.js` | `CalendarScreen` | ✔ |
| Day cells: status tint, today ring, selected, future, balance-period outline | `views.js` + `style.css` | `DayCell` | ✔ |
| Status dot per day with transactions | `.calendar-status-dot` | `DayCell` (ring only) | ◑ |
| Legend, five entries | `views.js` `calendar-legend` | `LegendItem` | ✔ |
| Selected-day detail, total, rows, "Catat transaksi" | `views.js` | `CalendarScreen` | ✔ |
| Swipe inside card changes month | `gestures.js` `swipeOnCalendar` | `SwipeableCalendarCard` | ✔ |
| Tap on a date is never swallowed | `gestures.js` `suppressClickUntil` | drag claims only after 12 dp | ✔ |

## Laporan

| Element | Reference | Kotlin | Status |
|---|---|---|---|
| Wallet select in the heading | `views.js` `heading-select` | `ReportsScreen` | ✔ |
| Period segmented control (7 hari / Bulan ini / Tahun ini) | `report-period` | `SegmentedChoice` | ✔ |
| Two stat cards | `.report-stats` | `StatCard` | ✔ |
| Bar chart (7 bars / weeks / months) | `views.js` `bar-chart` | `ChartCard` | ✔ |
| "Kategori terbanyak" ranked list | `category-list` | `CategoryCard` | ✔ |
| "Per dompet" with Jatah/Pakai/Sisa as separate lines | `views.js` | `PerWalletCard` | ✔ |
| PDF range select + custom dates + "Ekspor PDF" | `views.js` `report-filter` | `ExportCard` | ✔ |
| All transactions, four type chips, "Tampilkan 30 lagi" | `views.js` | `AllTransactionsCard` | ✔ |

## Konfirmasi

| Element | Reference | Kotlin | Status |
|---|---|---|---|
| Onboarding card, four points, notice | `auto-capture-view.js` `renderOnboarding` | `InboxScreen` `Onboarding` | ✔ |
| Watched-app list with toggles | `ac-app-list` | `AppList` | ✔ |
| Header: pending count, Masuk/Keluar totals | `inboxHeader` | `InboxHeader` | ✔ |
| "Terima semua (N)" + held-back note | `ac-bulk` | `InboxHeader` | ◑ |
| Capture card: avatar, merchant, type mark, chips, amount | `card()` | `CaptureCard` | ✔ |
| Three labelled actions (Konfirmasi/Edit/Abaikan) | `ac-actions` | `ActionButton` | ✔ |
| Swipe right accepts, left ignores, 96 dp | `inbox-swipe.js` | `SwipeableCaptureCard` | ✔ |
| Loading skeleton | `skeleton()` | `Skeleton` | ◑ |
| Empty "Semua sudah beres" | `emptyState()` | `EmptyInbox` | ✔ |
| Read error + "Coba lagi" | `inbox-view.js` | `InboxScreen` | ✔ |
| Permission callout | `permissionCallout` | `PermissionCallout` | ✔ |

## Sheets

| Sheet | Reference | Kotlin | Status |
|---|---|---|---|
| Tambah transaksi (choice) | `modals.js` `renderTransactionChoiceModal` | `TransactionChoiceSheet` | ✔ |
| Catat / Edit transaksi | `renderTransactionModal` | `TransactionEntrySheet` | ✔ |
| Konfirmasi transaksi (from capture) | same, `draft.acId` | `TransactionEntrySheet` | ◑ |
| Transfer antar dompet | `renderTransferModal` | `TransferSheet` | ✔ |
| "Butuh dua dompet" | `renderTransferModal` early return | `TransferSheet` | ◑ || Transfer date picker (themed) | `renderTransferDatePicker` | `components/DatePicker.kt` `DateField` (Monday-first) | ✔ |
| Pengaturan | `renderWalletsModal` | `SettingsSheet` | ✔ |
| Dompet baru / Ubah dompet | `renderWalletForm` | `WalletFormSheet` | ✔ |
| Atur kategori | `renderCategoriesModal` | `CategoriesSheet` | ◑ |
| Kategori baru / Ubah kategori | `renderCategoryForm` | `CategoryFormSheet` | ◑ |
| Teks sambutan | `renderGreetingModal` | `GreetingSheet` | ◑ |
| Konfirmasi (destructive) | `renderConfirmation` | `ConfirmationSheet` | ✔ |
| Time picker | `ui.js` `renderTimePicker` | `TimePickerPanel` (inside Pengaturan) | ✔ |
| Backup catatan | `backup-view.js` | `BackupSheet` | ✔ |
| Notifikasi dipantau | `renderAutoCaptureSettings` | `AutoCaptureSettingsSheet` | ◑ |
| Uji parser (debug) | `renderParserTest` | - | - |

> "Uji parser" is a debug-only panel in the reference. The native build keeps the
> debug entry point in `AutoCapturePlugin`-equivalent code but has no UI for it;
> it is not user-visible in a release build either way.

## Gestures

| Gesture | Reference | Kotlin | Status |
|---|---|---|---|
| Swipe in calendar card = month | `gestures.js` | `SwipeableCalendarCard` | ✔ |
| Swipe outside card = page | `gestures.js` | `PagePager` | ✔ |
| Inbox swipe: right accept / left ignore, 96 dp | `inbox-swipe.js` | `SwipeableCaptureCard` | ✔ |
| Sheet drag-down to dismiss, 120 dp | `sheet.js` | `SheetScaffold` header + content at scroll top | ✔ |
| Android Back: picker → sheet → stack → Beranda | `back.js` `handleBack` | `App.kt` `BackHandler` | ✔ |
| Escape = Back | `back.js` | hardware Back only | - |

## Native behaviour

| Behaviour | Reference | Kotlin | Status |
|---|---|---|---|
| Daily reminders, exact alarms, boot reschedule | `DailyAlarmReceiver.java` | reused unchanged | ◑ |
| Notification snapshot written on every save | `notifications.js` `syncNotifications` | `AppViewModel.syncNotifications` | ◑ |
| Auto-capture store, dedupe, claim-once | `auto_capture.db` + `AutoCaptureStore` | reused unchanged | ◑ |
| Merchant rule learning | `learnMerchantRule` | `AutoCaptureActions.claimAfterSave` | ◑ |
| PDF export, same geometry | `FinanceExportPlugin.java` | `native/PdfExporter.kt` | ✔ |
| Backup share via FileProvider | `FinanceExportPlugin` | `PdfExporter.share` | ✔ |
| Calendar reminder, no duplicate events | `calendar-reminder.js` | `native/CalendarReminder.kt` | ◑ |
| `dompetjatah://inbox` deep link | `back.js` | `MainActivity.handleIntent` | ◑ |

## Copy

All Indonesian strings are copied verbatim from the reference. The list below is
the set that a reviewer should diff against screenshots; anything not listed is a
label that also appears in the tables above.

- Greeting defaults: "Halo, tetap di jalur" / "Setiap keputusan kecil bikin uangmu bertahan lebih lama"
- Alert: "[Dompet] Kamu keluar jatah. Uangmu sekarang cukup untuk sekitar N hari lagi."
- Balance: "Cukup sekitar N hari lagi" / "Jatah harian sudah terpakai" / "Perkiraan habis …"
- Wallet card: "Cukup N hari · sisa jatah Rp…" / status "Aman · Hampir habis · Keluar jatah · Habis"
- Empty: "Belum ada pengeluaran" / "Catat yang pertama, biar jatahmu terpantau."
- Setup: "Uangmu, punya arah yang jelas." / "Disimpan di perangkatmu, tanpa perlu akun."
- Inbox: "Catat otomatis, tetap kamu yang putuskan" / "Semua sudah beres"
- Errors: every message in `backup.js`, `submits.js`, `forms.js`

## What is deliberately different

| Change | Why |
|---|---|
| Settings icon always in the top bar | The web build showed it only under 760 dp and hid the heading action there; the native shell is phone-only, so the always-visible icon is the same affordance. |
| Custom navigation icons | Native only. Stored on the device, never in the backup file, so backups stay interchangeable. |
| Escape key | There is no physical Escape on Android. |
| "Uji parser" debug panel | Debug-only in the reference too; no user-visible surface in a release build. |
| Status dot inside a calendar day | The native cell uses the day's tint plus a ring instead of a 3 px dot under the number; the colour and the accessible label carry the same status. |
