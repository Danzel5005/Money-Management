# Auto-catat dari Notifikasi: Technical Audit (Phase 0)

Repository: `Danzel5005/Money-Management`
Audit date: 2026-11-30
Audited revision: `3d28bb0` (branch `notification-notes`)
Status: **PHASE 0 COMPLETE, IMPLEMENTATION BLOCKED PENDING APPROVAL**

No source file was modified during this audit. The only file created is this report.

---

> **Update 2026-12-24:** sections 1 to 15 describe the Capacitor build as audited. The
> Kotlin app in `android-kotlin/` reuses the capture classes; section 16 describes how
> they behave now and wins where the two disagree.

## 1. Actual technology stack

Every value below was read from the repository, not assumed.

| Area | Finding | Evidence |
|---|---|---|
| Frontend framework | **None.** Hand-written DOM, no React/Vue/Svelte/RN | `src/*.js`, no framework in `package.json` |
| Language | **Plain JavaScript ES modules**, no TypeScript | `"type": "module"`, no `tsconfig.json` |
| Bundler | **Vite 8.3.6** | `package.json` → `devDependencies` |
| Native shell | **Capacitor 8.6.0** | `@capacitor/core`, `@capacitor/android` |
| Android app id | `com.dompetjatah.app` | `capacitor.config.json`, `android/app/build.gradle` |
| Android native language | **Java only**: 5 files, 0 Kotlin files | `android/app/src/main/java/com/dompetjatah/app/` |
| Kotlin toolchain | **Absent.** No `kotlin-android` plugin in any gradle file | grep for `kotlin` in `*.gradle` → no matches |
| minSdk / targetSdk / compileSdk | **24 / 36 / 36** | `android/variables.gradle` |
| AGP / Gradle | 8.13.0 / 8.14.3 | `android/build.gradle`, wrapper properties |
| JDK used for baseline build | Temurin **25.0.5.1** | `java -version` |
| Database engine | **none**: `localStorage` JSON blob | `controller.js:15,59,78` |
| State management | Single mutable module-level `state` object + full re-render | `controller.js:28`, `render()` |
| Navigation | 3 in-page views (`home`, `calendar`, `reports`) + swipe | `controller.js:21`, `navItems()` |
| UI components | Template-literal HTML strings; `ui.js` helpers (`icon`, `rupiah`, `modalShell`, `selectField`) | `src/ui.js` |
| Design tokens | CSS custom properties on `:root` | `style.css:1-18` |
| Animation library | **None.** CSS only | `style.css` |
| Reduced motion | **Supported** | `style.css:259` |
| Dark theme | **DOES NOT EXIST.** Light-only palette, no `prefers-color-scheme` | grep → no matches |
| Testing | **`node --test`** (built-in, zero deps) | `package.json` → `"test": "node --test"` |
| Native unit test deps | JUnit 4.13.2 already declared | `android/app/build.gradle` → `testImplementation` |
| Existing native plugins | `DailyNotifications`, `FinanceExport` | `MainActivity.java` |
| Existing Android permissions | INTERNET, READ_CALENDAR, WRITE_CALENDAR, POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM, RECEIVE_BOOT_COMPLETED | `AndroidManifest.xml` |
| CI | **None** | `.github/` contains only agent prompt files |

---

## 2. Current architecture

```
index.html → src/main.js → src/controller.js (the application)
                              ├── budget.js   pure calculation + migration  (unit-tested)
                              ├── views.js    renderHome / renderCalendar / renderReports
                              ├── modals.js   all modal markup
                              └── ui.js       formatting + icon + form helpers

state (single mutable object)
   ⇅  JSON.stringify / JSON.parse
localStorage["dompet-jatah-v1"]

Capacitor bridge → DailyNotificationsPlugin.java (alarms)
                 → FinanceExportPlugin.java     (PDF)
                 → CapacitorCalendar            (device calendar)
```

The whole app re-renders by assigning `app.innerHTML` (`controller.js:112`). There is no component tree and no diffing. Any new UI must follow the same string-template + `data-action` delegation pattern.

### Canonical financial record shape

Defined at `controller.js:842`:

```js
{ id, type: "expense"|"income", walletId, amount, category, note, date, time, timestamp }
```

Constraints enforced today:
- `amount` must be a positive `Number.isSafeInteger` (integer rupiah, no cents): `controller.js:828`
- `walletId` must reference an existing wallet
- `category` must exist in `state.categories[type]`
- Expense may not exceed available wallet balance
- `id` comes from `crypto.randomUUID()`

Categories are **plain strings**, not rows with ids (`budget.js:1-2`). This matters: the proposed `suggested_category_id` / `merchant_rules.category_id` must store a category **name**, not a numeric id.

### Data history and migration

`migrateLegacyState()` (`budget.js:234`) already exists and is unit-tested. It migrates the v0 single-wallet shape to the v1 multi-wallet shape and runs on every load. There is **no backup/restore feature**. There is no version counter in the stored object.

---

## 3. Database architecture and the central problem

**Canonical financial data lives in WebView `localStorage`, keyed `dompet-jatah-v1`.**

`localStorage` is owned by the WebView's Chromium storage partition. Native Kotlin/Java **cannot read or write it**. There is no external SQLite database today; `android/` has no Room, no `SQLiteOpenHelper`, no schema, no migration files.

This directly conflicts with the hard requirement:

> "The native service must write directly to the canonical local database."

`NotificationListenerService` runs with no WebView and no JS runtime. It therefore cannot reach `localStorage` under any circumstance. The current storage layer is architecturally incapable of satisfying the requirement.

### Options considered

**Option A: migrate canonical data to native SQLite, frontend reads via bridge.**
Rewrite essentially all of `controller.js` (44 KB) and `budget.js`, ship a one-shot migration of existing user records out of `localStorage`, and add a bridge read path for every view. This is a full data-layer rewrite of a financial app with real user data, no backup feature, and no rollback path. Rejected: it is the opposite of the smallest safe change and risks silent data loss.

**Option B (recommended): native SQLite for the *pending inbox only*; `localStorage` remains the sole source of final financial records.**
The native service owns a small private SQLite database holding only **pending captures** (proposals). Nothing in it is a financial record. On *Accept*, the frontend reads the pending row over the bridge and creates the transaction through the **existing, validated** path at `controller.js:820-857`, so all current validation still applies. Final transactions never exist in two places.

Why this satisfies "do not introduce two independent databases for financial records": the pending inbox is a **staging queue of unconfirmed proposals**, which the product spec itself says must never be financial records. There remains exactly one store of financial truth. The alternative reading, one database for both, is unreachable without a data-layer rewrite.

**This choice needs explicit approval before Phase 1.** It changes nothing about existing user data, needs no migration, and has no data-loss path, but it is a deliberate deviation from a literal reading of the spec.

---

## 4. Baseline results (measured, not assumed)

| Check | Command | Result |
|---|---|---|
| Existing tests | `npm test` | **PASS, 19/19, 0 fail** |
| Frontend build | `npm run build` | **PASS**: 29 modules, dist in 471 ms |
| Capacitor sync | (implicit in `build`) | not separately run in Phase 0 |
| Android build | `android\gradlew.bat --offline assembleDebug` | **PASS, exit 0**, `app-debug.apk` 7.0 MB |
| Native unit tests | (none exist) | 2 Capacitor placeholder tests only |

There are **no pre-existing failures**. Any failure after Phase 1 is ours.

---

## 5. BLOCKING FINDINGS: approval required

### B1. `android/app/` is git-ignored: all native source is untracked

Root `.gitignore` contains:

```
android/app
```

`git ls-files android` returns **15 files**: only gradle wrapper/config. It does **not** include `AndroidManifest.xml`, `MainActivity.java`, `DailyNotificationsPlugin.java`, `FinanceExportPlugin.java`, or either receiver. Those files exist on disk but are invisible to git.

Consequence: every line of native work for this feature (`NotificationListenerService`, the plugin, the parser engine, the manifest entry, the SQLite helper) would be untracked and would never reach `origin`. Worse, these files are already at risk today, a clean clone cannot reproduce the current APK.

The line was added in commit `2554cb8` ("Changed gitignore rule"). A local *staged but uncommitted* edit on branch `notification-notes` already attempts a partial fix by adding `android/idea`, which suggests this is a known-but-unresolved problem.

**Required decision:** I recommend removing `android/` and `android/app` from `.gitignore` and committing the native sources (`app/src/**`, build files), while keeping genuine build output (`android/app/build/`, `.gradle`, `local.properties`) ignored. This is a prerequisite for "use a dedicated branch and commit each phase". I will not do it silently because it stages ~70 files the user may not expect.

Until this is resolved, Phase 1 cannot be committed and the feature cannot be delivered.

### B2. Kotlin is not available: the codebase is 100% Java

The spec asks for Kotlin. There is no Kotlin Gradle plugin, no Kotlin stdlib dependency, and no `.kt` file anywhere. The four existing native classes are Java and follow a consistent Capacitor Java pattern.

Two paths:
- **Add Kotlin**: adds `org.jetbrains.kotlin.android` classpath, the Kotlin plugin, and stdlib. Costs two new build dependencies, a longer build, and produces a mixed-language module.
- **Use Java**: zero new dependencies, matches all existing native code, same runtime guarantees. Every spec requirement (`NotificationListenerService`, direct SQLite writes, background operation) is fully achievable in Java.

**Required decision.** My recommendation is **Java** for the native layer: it is the smaller change and keeps the module internally consistent, which the repo-first principle favours. If Kotlin is mandatory, I will add the toolchain, please confirm.

### B3. Dark mode does not exist

The acceptance criteria require "Light and dark themes work" and the design section says to preserve them. The application is light-only; there is no `prefers-color-scheme` block and no dark token set. There is nothing to preserve.

**Required decision:** either (a) scope dark mode out of this feature and mark the criterion N/A, or (b) treat a full dark-token pass over `style.css` (42 KB, ~40 components) as separate approved work. Shipping the inbox with a hardcoded dark palette would break the existing visual identity, which the spec forbids.

---

## 6. Provider package verification

Each package id below was fetched live from Google Play on **2026-11-30** and confirmed by its `og:title` metadata. None was invented.

| Provider | Package | Play Store title returned | Status |
|---|---|---|---|
| GoPay | `com.gojek.gopay` | GoPay: Transfer, Bayar, QRIS | **verified** |
| OVO | `ovo.id` | OVO | **verified** |
| DANA | `id.dana` | DANA Dompet Digital Indonesia | **verified** |
| ShopeePay | `com.shopeepay.id` | ShopeePay – Dompet Serba Bisa | **verified** |
| BCA mobile | `com.bca` | BCA mobile | **verified** |
| Livin' by Mandiri | `id.bmri.livin` | Livin' by Mandiri | **verified** |
| BRImo | `id.co.bri.brimo` | BRImo | **verified** |
| Jago | `com.jago.digitalBanking` | Bank Jago/Jago Syariah | **verified** |

Notes and caveats recorded honestly:
- Livin' by Mandiri transaction emails are also read from Gmail notifications (`com.google.android.gm`). Other mail is ignored and not logged. When the notification does not carry the amount, the capture waits in Konfirmasi until the user fills it in.
- `id.co.ovo`, and `com.jago.digitalbanking` (lowercase `b`) return **404**. The correct ids are `ovo.id` and `com.jago.digitalBanking` (case-sensitive). Do not "fix" the capital letter.
- Also verified as distinct apps, not yet in scope: `com.bca.mybca.omni.android` (myBCA) and `com.bcadigital.blu` (blu by BCA).
- Package name verification **does not verify notification text format**. Parsers are written against documented and commonly reported formats and marked `BETA`. BCA in particular is known to redact amounts in some notification variants; its parser will ship but is expected to match a lower share of messages. That stays documented, not hidden.

---

## 7. Proposed native integration

```
NotificationListenerService  (Java, no WebView, no JS)
   │  android.permission.BIND_NOTIFICATION_LISTENER_SERVICE
   ├─ 1. package allow-list check        (native SQLite: monitored_apps)
   ├─ 2. parser registry dispatch        (per provider + generic)
   ├─ 3. validation (amount > 0, safe integer, type known)
   ├─ 4. exact dedupe                    (hash of pkg+id+tag+content+postTime)
   ├─ 5. cross-source candidate marking  (±2 min, same amount+type → flag, never auto-drop)
   ├─ 6. merchant rule lookup            (native SQLite: merchant_rules)
   └─ 7. INSERT pending_transactions     (status='pending')
                    │
                    ▼
        AutoCapturePlugin (Capacitor, Java)
                    │  getPermissionStatus / openNotificationAccessSettings
                    │  getMonitoredApps / setMonitoredApp
                    │  getPendingTransactions / acceptTransaction / ignoreTransaction
                    │  updatePending / deleteAllPending / runParserTest / addListener
                    ▼
        controller.js  ── accepts → existing validated transaction path
```

Manifest additions:
```xml
<service android:name=".autocapture.TransactionNotificationListener"
         android:exported="true"
         android:label="@string/auto_capture_service_label"
         android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">
  <intent-filter>
    <action android:name="android.service.notification.NotificationListenerService"/>
  </intent-filter>
</service>
```

`android:exported="true"` is mandatory for a listener service (the system binds it). The `BIND_…` permission is what prevents other apps from binding. Notification Access is a **special** permission granted in system settings, `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS`: and is checked with `NotificationManagerCompat.getEnabledListenerPackages()`. It is not a runtime permission and must never be requested with `requestPermissions()`.

### Background behaviour (documented limit, not promised)

| Situation | Behaviour |
|---|---|
| App backgrounded | Service keeps receiving. Works. |
| WebView destroyed, process alive | Service keeps receiving and writing. Works. |
| Process killed by system | Service restarted by OS when a notification arrives (listener services are rebindable). Usually works. |
| **User force-stop** | **Does not work.** Android blocks the app until the user opens it again. |
| Device reboot | Listener auto-rebinds on boot; no extra permission needed. |
| Notification Access revoked | Service unbound immediately. Frontend must detect and show onboarding again. |
| OEM aggressive battery management (Xiaomi/OPPO/Vivo) | May suppress. UI must guide the user; no guarantee is claimed. |

---

## 8. Proposed database integration

Native, app-private SQLite via `SQLiteOpenHelper` (no Room → no new dependency, no annotation processor). File: `getApplicationContext().getDatabasePath("auto_capture.db")`.

```sql
CREATE TABLE pending_transactions (
  id                TEXT PRIMARY KEY,          -- UUID, ids stay strings like the app
  source_package    TEXT NOT NULL,
  amount            INTEGER NOT NULL,          -- integer rupiah, same as existing
  type              TEXT NOT NULL CHECK (type IN ('income','expense')),
  merchant          TEXT,
  suggested_category TEXT,                     -- category NAME, not id (see §2)
  posted_at         INTEGER NOT NULL,          -- epoch millis
  status            TEXT NOT NULL DEFAULT 'pending'
                    CHECK (status IN ('pending','accepted','ignored')),
  dedupe_key        TEXT NOT NULL UNIQUE,      -- enforces exact dedupe at the DB level
  confidence        INTEGER NOT NULL DEFAULT 0,
  parser_version    INTEGER NOT NULL,
  possible_duplicate INTEGER NOT NULL DEFAULT 0,
  created_at        INTEGER NOT NULL,
  updated_at        INTEGER NOT NULL,
  confirmed_at      INTEGER,
  raw_text          TEXT                        -- NULL unless debug raw logging is ON
);
CREATE INDEX idx_pending_status ON pending_transactions(status, posted_at DESC);

CREATE TABLE merchant_rules (
  merchant_normalized TEXT PRIMARY KEY,
  category            TEXT NOT NULL,
  confirm_count       INTEGER NOT NULL DEFAULT 1,
  updated_at          INTEGER NOT NULL
);

CREATE TABLE monitored_apps (
  package_name TEXT PRIMARY KEY,
  label        TEXT NOT NULL,
  enabled      INTEGER NOT NULL DEFAULT 0,
  updated_at   INTEGER NOT NULL
);
```

`dedupe_key UNIQUE` makes exact deduplication a database guarantee rather than application logic, a reposted notification cannot create a second row even if the service races itself.

`id` is also the idempotency key for acceptance: accepting flips `status='pending'` → `'accepted'` inside a transaction and returns the row; a repeat call finds a non-pending row and returns "already handled" instead of creating a second transaction. That is the only safe way to honour "accepting twice must create exactly one transaction" given the final record lives in `localStorage`.

**No migration of existing data is required** under Option B. `localStorage` is untouched. Rollback = remove the feature; no user record is ever rewritten.

---

## 9. Security and privacy risks

| Risk | Mitigation |
|---|---|
| Notification text is very sensitive (balances, OTPs) | `raw_text` NULL by default; 30-day purge job when enabled; never logged in release |
| `android:allowBackup="true"` would copy the pending DB to Google cloud | **Must** add `android:fullBackupContent` / `dataExtractionRules` excluding `auto_capture.db`. Currently unmitigated. |
| OTP leakage into the inbox | Hard exclusion filter runs **before** parsing, on both title and text |
| Debug bypass used in production | Test path compiled out via `BuildConfig.DEBUG`; verified by inspecting the release APK |
| Destructive delete | Confirmation dialog + transaction wrapper, matching `runConfirmation()` |
| INTERNET permission | Already present for unrelated existing features. This feature adds **no** permission, no network call, no analytics, no remote asset. |
| Remote fonts | None; `Segoe UI`/Arial are system fonts. Nothing to change. |

---

## 10. Implementation risks

| # | Risk | Impact | Plan |
|---|---|---|---|
| R1 | Spec says Kotlin, repo is Java (§5-B2) | Mixed language or deviation | **Decision needed** |
| R2 | Native sources untracked (§5-B1) | Work cannot be committed | **Decision needed** |
| R3 | Canonical store unreachable from native (§3) | Feature cannot write financial rows natively | **Option B approval** needed |
| R4 | Two copies of the parser (JS test + native) could drift | Wrong classification in production | Single source: parsers exist **only** in native; tested with JUnit; JS `runParserTest` delegates to native. No mirrored logic. |
| R5 | Provider formats change without warning | Missed or wrong captures | `parser_version` stored per row; `confidence`; generic fallback returns `null` rather than guessing; parser test screen lets the user report misses |
| R6 | Re-render wipes inbox scroll/state | UX regression | Inbox reads from native and re-renders only its own section; `listLimit` pattern already exists |
| R7 | `crypto.randomUUID()` needs a secure context | Inbox ids must be generated natively anyway | Native generates UUIDs; JS never mints pending ids |
| R8 | 48dp touch targets vs. current 38px `.icon-button` | Accessibility criterion | New controls use ≥48dp; existing buttons left alone (out of scope) |
| R9 | Large pending lists | Jank | Indexed query, `LIMIT`+paging matching `listLimit`, string-template rows |
| R10 | No dark theme (§5-B3) | Acceptance criterion unverifiable | **Decision needed** |

---

## 11. Proposed file changes

### New: native (`android/app/src/main/java/com/dompetjatah/app/`)
| File | Purpose |
|---|---|
| `autocapture/AutoCaptureDb.java` | `SQLiteOpenHelper`, schema, all queries, transactions |
| `autocapture/AutoCaptureStore.java` | Repository: monitored apps, pending CRUD, accept/ignore, merchant rules |
| `autocapture/NotificationProcessor.java` | The pure pipeline (filter → parse → validate → dedupe → persist); testable without Android |
| `autocapture/ParsedTransaction.java` | Value object returned by parsers (`null` when not a transaction) |
| `autocapture/Money.java` | Indonesian currency parser using `BigDecimal` → integer rupiah |
| `autocapture/TransactionNotificationListener.java` | `NotificationListenerService` entry point |
| `autocapture/AutoCapturePlugin.java` | Capacitor bridge |
| `autocapture/parsers/*.java` | `Parser` interface + registry + 8 provider parsers + generic fallback + OTP/promo filter |

### New: tests (`android/app/src/test/java/com/dompetjatah/app/`)
`MoneyTest`, `ParserRegistryTest`, `ProviderParserTest` (per-provider fixtures), `NotificationProcessorTest` (dedupe, classification, exclusion), `MerchantRuleTest`

### New: frontend (`src/`)
| File | Purpose |
|---|---|
| `auto-capture.js` | Thin bridge wrapper + pure formatting/grouping helpers (unit-testable under `node --test`) |
| `auto-capture.test.js` | Tests for grouping, totals, accept-all eligibility, dedupe-candidate labelling |
| `auto-capture-view.js` | Inbox + onboarding + settings markup (string templates, existing tokens) |

### Modified
| File | Change |
|---|---|
| `src/controller.js` | Register plugin, add `inbox` view + nav entry, accept flow reusing the validated transaction path, `visibilitychange` recheck |
| `src/style.css` | Inbox/onboarding styles using existing `:root` tokens |
| `src/modals.js` | Edit bottom sheet, accept-all and delete-all confirmations |
| `android/app/src/main/AndroidManifest.xml` | Listener service + backup exclusion |
| `android/app/src/main/java/.../MainActivity.java` | `registerPlugin(AutoCapturePlugin.class)` |
| `android/app/src/main/res/values/strings.xml` | Service label |
| `.gitignore` | **Only if B1 approved** |
| `README.md` | Feature documentation |

### Deleted
None. No existing file is removed or rewritten.

---

## 12. Proposed additional dependencies

| Dependency | Needed? | Justification |
|---|---|---|
| AndroidX `core` | already present | `NotificationManagerCompat` |
| JUnit 4.13.2 | already present | JVM parser tests, **no new test dependency** (satisfies §6.6's "smallest appropriate") |
| Room | **no** | `SQLiteOpenHelper` suffices; avoids annotation processing |
| Kotlin stdlib + plugin | **only if B2 = Kotlin** | - |
| JS animation/gesture library | **no** | `prefers-reduced-motion` already handled; swipe uses existing `touchstart`/`touchend` pattern at `controller.js:550` |
| Date-picker library | **no** | native `<input type="datetime-local">`, consistent with existing `<input type="time">` usage |

Target: **zero new npm packages, zero new Gradle dependencies** (unless Kotlin is chosen).

---

## 13. Testing strategy

**Frontend (`npm test`, `node --test`)**: existing 19 must stay green, plus new tests for grouping (Hari ini/Kemarin/tanggal), incoming/outgoing totals, accept-all eligibility excluding `possible_duplicate`, and undo state transitions.

**Native (`android\gradlew.bat testDebugUnitTest`, JUnit)**: money parsing (thousand vs decimal, `Rp25.000,50`, `IDR 1.250.000`, ambiguous input → reject), every provider parser with valid expense/income/decimal/invalid/OTP/promo/unknown fixtures, exact dedupe, cross-source candidate flagging, merchant rule precedence, and accept idempotency (accept twice → one row accepted, second call a no-op).

**Manual Android**: documented ADB procedure. `adb shell cmd notification post` originates from `com.android.shell`, so a **debug-only** `runParserTest(packageName, title, text)` bridge method is required to exercise a provider parser with a real package name; it is compiled out of release builds.

**Verification gate per phase:** `npm test` → `npm run build` → `gradlew assembleDebug` → `git diff` review for unrelated edits.

---

## 14. What I need approved before writing code

1. **B1**: Remove `android/` and `android/app` from `.gitignore` and commit the existing untracked native sources? (Without this nothing native can be committed.)
2. **B2**: Native in **Java** (recommended, 0 new deps, matches codebase) or **Kotlin** (spec literal, 2 new build deps, mixed-language module)?
3. **B3**: Dark mode: scope out as N/A, or approve a separate full dark-token pass?
4. **§3**: Approve **Option B**: native SQLite holds only the pending inbox; `localStorage` stays the single source of financial truth; Accept flows through the existing validated path. (Option A is a full data-layer rewrite with real data-loss risk and is not recommended.)

Recommended implementation order once approved: native foundation → pending DB → parsers (Java, JUnit) → pipeline → onboarding/settings → inbox → polish → regression, one commit per phase on `feature/auto-notification-capture` from `main`.

---

## 15. Unverified / explicitly out of scope

- Actual notification **text** for each provider was not captured from a device in this environment. Parsers will be written against documented and commonly reported formats and marked `BETA` in the UI; `confidence` reflects that.
- OEM battery settings deep links are not hardcoded, only `ACTION_NOTIFICATION_LISTENER_SETTINGS` and the standard battery-optimisation intent are used, with manual instructions otherwise.
- No release build was produced; only `assembleDebug` was verified.
- `npm run android:sync` was not run separately in Phase 0, so `android/app/src/main/assets/public/` still holds the previous bundle. It will be refreshed on the first Phase 1 build.

---

## 16. Hardening in the Kotlin app (2026-12-24)

Scope: `android-kotlin/app/src/main/java/com/dompetjatah/app/autocapture/`. The package, the
service class and `auto_capture.db` keep their names, because the user's notification access
is stored against the component name.

### 16.1 Pipeline

```
onNotificationPosted / catch-up on connect
   ├─ supported package, app enabled       (before any content is read)
   ├─ ongoing / group summary filter
   ├─ NotificationText                     joins title, big title, text, big text, lines
   ├─ ParserRegistry -> ParseResult        a transaction, or the reason there is none
   ├─ AutoCaptureStore.insert              duplicate check + insert in one transaction
   └─ capture_log                          one line per watched notification
```

### 16.2 Database v3

| Change | Detail |
|---|---|
| `pending_transactions.content_hash` | Hash of package, id, tag, title and text. Copied from `dedupe_key` for existing rows. |
| `pending_transactions.dedupe_key` | Now a hash of `content_hash` and `posted_at`. Existing rows keep their old value. |
| `idx_pending_content` | `(content_hash, posted_at)` |
| `capture_log` | `posted_at`, `source_package`, `result`, `reason`. At most 200 rows and 14 days. |

The migration only adds. Every statement can run twice, because the service and the UI each
open their own `SQLiteOpenHelper` and that class reads the version before it takes the lock.

A row is a duplicate when the same `content_hash` was posted at most 2 minutes apart, whatever
the status of the stored row. Rows from v2 were hashed over one text field only, so a second
hash over those same fields recognises them, and only at the identical post time.
Cross-source duplicates are still flagged, never dropped.

**Known limit:** two real payments with the same id, tag and text within 2 minutes become one
row. The second one shows as `DUPLICATE` in the log.

### 16.3 Connection

- Access and connection are separate: `CONNECTED`, `NO_PERMISSION`, `DISCONNECTED`. Connected
  means `onListenerConnected()` ran and neither a disconnect nor `onDestroy()` followed.
- `requestRebind` runs on disconnect and when the app comes to the front, only when access is
  granted and the listener is not connected, at most once per 10 seconds. Android may ignore it.
- On connect, notifications still in the shade and younger than 24 hours are processed. A
  dismissed notification cannot be recovered. "Hapus semua yang menunggu" stores its time, so
  catch-up does not refill the queue.
- More than one catch-up result gives one summary notification.

### 16.4 Parser rules (version 2)

- Each figure is the main amount, a balance, a fee or a bonus. Two different main amounts are
  refused. A fee counts as the transaction only when nothing else was paid.
- Promo words refuse a text unless one sentence proves a finished transaction: action, main
  amount and outcome, with no promo word, condition or question before that proof ends.
- "Kode" with 4 to 8 digits is an OTP unless it is a transaction, reference or payment code. A
  request to keep it secret makes it an OTP again.
- Direction comes from the sentence that holds the amount. Contradicting signals are refused.
- `GenericParser` was removed. Its rules were a subset of every provider parser, and as a
  fallback it could accept a BCA digest that `BcaParser` had refused.

### 16.5 Privacy

`capture_log` never receives the title, text, amount or merchant. Apps that are not watched are
not logged and their text is not read. Android 15+ may replace sensitive text before the
listener sees it; that arrives without an amount and is logged as `NO_AMOUNT`, with no check
for a specific wording.

### 16.6 Open points

- Fixtures are synthetic, apart from the myBCA and GoPay texts marked as real in
  `ParserFixtureTest`.
- The Gojek and Shopee main apps may send wallet notifications under their own package. The
  real sender must be read on a device before either package is added.
- A failed payment ("Pembayaran Rp25.000 ke Toko gagal") still reaches the inbox as an expense.
- "berhasil masuk" counts as a login text, so "Dana Rp50.000 berhasil masuk" is refused.
- A top-up reported by a bank app is read as income, although the money leaves that bank.
