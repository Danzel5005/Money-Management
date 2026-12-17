# Rewrite risks

What can go wrong, how it would show up, and what is in place to catch it.

Ordered by what would hurt most: losing data, then breaking a granted
permission, then parity drift, then polish.

## 1. Losing data during the migration (highest)

**How it could happen.** The Capacitor build's document lives in WebView
localStorage. Reading it means running a hidden WebView on `https://localhost`
and evaluating JavaScript. Anything that makes that read fail — WebView not
initialised, a security patch, a device with WebView disabled, a layout change in
Chromium's storage backend — returns "nothing".

**How it did happen.** During this rewrite, the first build treated a failed
read as "no data saved" and flagged the migration complete with zero records. The
device still held the old document. That is precisely the failure the spec
forbids, so it is now impossible by construction.

**What prevents it now.**

- A `Result.Unavailable` from the reader is never a fresh install. It routes to
  the recovery screen.
- A successful read that returns nothing is only a fresh install if
  `app_webview/` does not exist. If the profile exists, it is a failed read.
- The raw bytes are written to `filesDir/migration/legacy-state.json` before
  anything is parsed, and that file is never deleted.
- The import is verified (wallet count, entry count per type, per-wallet balance,
  total sum) before `migrated.flag` is written.
- `LegacyLocalStorageTest` and `NormaliseTest` pin the decoder and every
  migration rule; `DocumentRepositoryTest` pins the atomic write.
- Observed on the reference device: 1 wallet Rp3.000.000, 1 expense Rp17.500,
  balance Rp2.982.500 before and after, reminder times and theme preserved.

**Remaining risk.** The read is a one-shot path that cannot be unit tested
against a real WebView profile. It is exercised end to end on the emulator with
the actual Capacitor data, but a device with WebView disabled entirely would land
on the recovery screen and cannot self-heal. The raw file is still exported from
there.

## 2. Losing a granted permission or pending alarm on update

**How it could happen.** Android stores notification-listener access and pending
alarms against component names. Renaming `TransactionNotificationListener`,
`DailyAlarmReceiver`, `AlarmRescheduleReceiver` or `MainActivity` silently revokes
them; changing `applicationId` or the FileProvider authority breaks sharing.

**What prevents it.** All four class names and the authority
`${applicationId}.fileprovider` are unchanged, and the auto-capture store and
reminder receiver are the *original Java files*, not ports. `versionCode` is 2 so
the install is an update, signed with the same debug keystore — verified by
comparing certificate SHA-256 digests before installing, and by `firstInstallTime`
staying at its original value after the update.

**Remaining risk.** A release build needs the same keystore the shipped APK was
signed with. The installed APK on the reference device is debug-signed; if a
release APK is signed with a different key, the install-over is impossible.

## 3. Writing the wrong document shape

**How it could happen.** The native build now owns the document. A field renamed
or dropped by a refactor would make a later backup unreadable by the old app, or
make the next launch read back something different from what was saved.

**What prevents it.** Model classes carry unknown keys through
(`extra` maps merged into the JSON on write), so a save cannot silently drop a
field. `BackupTest` round-trips both directions including 10,000 entries and
unknown fields. A Kotlin export was fed to the reference `parseBackup` and
matched.

## 4. Parity drift

**How it could happen.** Compose has no CSS; a token or a copy string can drift
while the layout still looks plausible.

**What prevents it.** Tokens are copied value for value into `theme/Colors.kt`
and `theme/Theme.kt`. All copy is verbatim. `docs/PARITY.md` lists each screen,
sheet and gesture with the reference location next to the native one. Four pages
and five sheets were walked on the emulator and compared against the reference
strings.

**Remaining risk.** Two items are marked ◑ in `PARITY.md` and are covered by unit
tests or by shared code rather than a device walkthrough: the nav badge count,
and the in-progress/held-back details of bulk accept.

## 5. Money formatting drift

**How it could happen.** `Intl.NumberFormat("id-ID")` in the browser vs hand-rolled
grouping; or rounding differences in the daily-allowance maths.

**What prevents it.** Formatting is one function, tested against the reference
outputs (`"Rp2.000.000"`, `"-Rp250.000"`, `"17 Des 2026"`, `"12.30"`). Integer
division uses `Math.floorDiv`; the one place the reference relied on float
arithmetic (`Math.ceil(allowance * 0.8)`) is reproduced in `Double` and pinned by
a test at the exact boundary.

## 6. Performance

**How it could happen.** A web-style "rebuild the page" render loop is not
possible in Compose, but an equivalent mistake is recomputing every wallet's
balance inside a per-day cell.

**What prevents it.** The calendar precomputes per-wallet date deltas once per
data change (`remember`), so a month render is O(days × wallets) with map
lookups, not O(days × entries). Lists are bounded (`listLimit`, `take(4)`).

**To measure.** Cold start and first-frame time of the native build against the
Capacitor build on the same emulator. Not yet measured; the web build's shell
boot cost is dominated by parsing ~250 KB of JS, which the native build does not
pay, but this is a claim to verify rather than assume.

## 7. Auto-capture: accepting a capture twice

**How it could happen.** The card can be tapped and swiped, and a double action
would record the purchase twice.

**What prevents it.** The record is written first and the queue row is claimed
afterwards, in one serialised coroutine per capture id; `claimForAccept` returns
the row only once, and a failed save never claims. A second action finds the row
already handled and records nothing.

**Remaining risk.** A kill between the document write and the claim leaves the
row pending while the record exists. The web build had the same window in the
opposite order. The consequence is a stale inbox row the user can ignore, never a
duplicate record.

## 8. Not measured yet

- Cold start and frame timing against the Capacitor build.
- R8 release build and its install-over.
- Screenshot-by-screenshot comparison at each font-size step in light and dark.
- Restore through the real system file picker (the SAF UI cannot be driven
  reliably through `uiautomator`; the restore path is covered by repository tests
  and the picker was confirmed to open).
